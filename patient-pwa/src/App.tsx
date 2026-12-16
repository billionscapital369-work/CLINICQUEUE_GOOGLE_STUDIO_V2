import { useEffect, useMemo, useState } from "react";
import { initializeApp, getApps, type FirebaseApp } from "firebase/app";
import { getAuth, signInAnonymously, signInWithCustomToken, onAuthStateChanged, type Auth } from "firebase/auth";
import { getFunctions, httpsCallable } from "firebase/functions";
import {
  getFirestore,
  collection,
  doc,
  query,
  where,
  onSnapshot,
  updateDoc,
  serverTimestamp,
  type Firestore
} from "firebase/firestore";
import { verifyPwaSessionWithApi } from "./license";

type Clinic = {
  id: string;
  clinicName: string;
  townOrCity: string;
  logoImageData?: string;
  address?: string;
  contactNumber?: string;
  whatsappNumber?: string;
  email?: string;
  workingDays?: number[];
  workingHours?: string;
  clinicInfo?: string;
  setupCompleted?: boolean;
  doctorName?: string;
  doctorSpecialization?: string;
  upiId: string;
  upiPayeeName: string;
  upiQrImageData?: string;
  minAdvanceInr: number;
  dailyCapacity?: number;
  sundayClosed?: boolean;
  active: boolean;
  themeId?: string;
  consultationStatus?: string;
  currentQueueNumber?: number;
  currentAppointmentId?: string;
};

type Doctor = {
  id: string;
  doctorId?: string;
  name: string;
  designation?: string;
  specialization?: string;
  qualification?: string;
  contactNumber?: string;
  photoImageData?: string;
  description?: string;
  active: boolean;
  isRemoved?: boolean;
  workingDays?: number[];
  startTime?: string;
  endTime?: string;
  currentLocationStatus?: string;
  consultationStatus?: string;
  activeOperatingDate?: string;
  currentQueueNumber?: number;
  currentAppointmentId?: string;
  extendedHoursNote?: string;
};

type AvailabilityPlan = {
  id?: string;
  doctorId?: string;
  dateKey?: string;
  status: string;
  returnDate?: string;
  note?: string;
};

type ResolvedAvailability = {
  status: string;
  returnDate?: string;
  note?: string;
  bookable: boolean;
};

type Booking = {
  appointmentId: string;
  queueNumber: number;
  queueLabel: string;
  bookingRef: string;
  reused: boolean;
};

type Appointment = {
  id?: string;
  queueNumber: number;
  queueLabel?: string;
  queueStatus: string;
  paymentStatus: string;
  paymentMethod?: string;
  patientName: string;
  operatingDate: string;
  bookingRef?: string;
  doctorId?: string;
  doctorName?: string;
  doctorSpecialization?: string;
  arrived?: boolean;
  paidAmountInr?: number;
};

const env = import.meta.env;
const DEFAULT_CLINIC_API_URL = "https://clinicqueue-licensed-clinic-api.ezygames1234.workers.dev";
const DEFAULT_FIRESTORE_DB_ID = "ai-studio-android-clinicqu-d90fe0ba-7acf-428e-ac17-bb65b0b1aa0f";

const CLINIC_API_URL =
  typeof env.VITE_CLINIC_API_URL === "string" && env.VITE_CLINIC_API_URL.startsWith("https://")
    ? env.VITE_CLINIC_API_URL.replace(/\/+$/, "")
    : DEFAULT_CLINIC_API_URL;

const FIRESTORE_DB_ID =
  typeof env.VITE_FIRESTORE_DATABASE_ID === "string" && env.VITE_FIRESTORE_DATABASE_ID.trim().length > 0
    ? env.VITE_FIRESTORE_DATABASE_ID.trim()
    : DEFAULT_FIRESTORE_DB_ID;

const firebaseConfig = {
  apiKey: env.VITE_FIREBASE_API_KEY,
  authDomain: env.VITE_FIREBASE_AUTH_DOMAIN,
  projectId: env.VITE_FIREBASE_PROJECT_ID,
  appId: env.VITE_FIREBASE_APP_ID || undefined,
  messagingSenderId: env.VITE_FIREBASE_MESSAGING_SENDER_ID
};

const requiredFirebaseConfig = [
  firebaseConfig.apiKey,
  firebaseConfig.authDomain,
  firebaseConfig.projectId,
  firebaseConfig.messagingSenderId
];
const configured = requiredFirebaseConfig.every(v => typeof v === "string" && v.length > 8);

let app: FirebaseApp | null = null;
let auth: Auth | null = null;
let db: Firestore | null = null;

if (configured) {
  app = getApps().length ? getApps()[0] : initializeApp(firebaseConfig);
  auth = getAuth(app);
  db = getFirestore(app, FIRESTORE_DB_ID);
}

const BOOKABLE_STATUSES = new Set(["IN_CLINIC", "IN_TOWN", "AVAILABLE_FOR_BOOKINGS"]);

function todayKey(): string {
  const now = new Date();
  const ist = new Date(now.getTime() + 330 * 60 * 1000);
  return ist.toISOString().slice(0, 10);
}

function addDays(dateKey: string, deltaDays: number): string {
  const [y, m, d] = dateKey.split("-").map(Number);
  const dt = new Date(Date.UTC(y, m - 1, d + deltaDays));
  return dt.toISOString().slice(0, 10);
}

function formatDateChip(dateKey: string): { dow: string; day: string; month: string } {
  const [y, m, d] = dateKey.split("-").map(Number);
  const dt = new Date(Date.UTC(y, m - 1, d));
  const dows = ["Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"];
  const months = ["Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"];
  return {
    dow: dows[dt.getUTCDay()],
    day: String(d).padStart(2, "0"),
    month: months[m - 1]
  };
}

function formatWorkingDays(days?: number[]): string {
  if (!Array.isArray(days) || days.length === 0) return "Every day";
  const names = ["Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"];
  return [...days].sort((a, b) => a - b).map(d => names[d] || "").filter(Boolean).join(", ");
}

function sortDoctorsWithDoctor1First(docs: Doctor[]): Doctor[] {
  return [...docs].sort((a, b) => {
    const rawA = (a.doctorId || a.id || "").trim();
    const rawB = (b.doctorId || b.id || "").trim();
    const numA = rawA.match(/^DR0*(\d+)$/i)?.[1];
    const numB = rawB.match(/^DR0*(\d+)$/i)?.[1];
    const valA = numA ? parseInt(numA, 10) : (rawA === "legacy-primary" ? 1 : 999999);
    const valB = numB ? parseInt(numB, 10) : (rawB === "legacy-primary" ? 1 : 999999);
    if (valA !== valB) return valA - valB;
    return rawA.localeCompare(rawB);
  });
}

function isDoctorScheduledOnDate(doctor: Doctor | undefined, dateKey: string): boolean {
  if (!doctor || !Array.isArray(doctor.workingDays)) return true;
  if (doctor.workingDays.length === 0) return false;
  const [y, m, d] = dateKey.split("-").map(Number);
  if (!y || !m || !d) return false;
  const weekday = new Date(Date.UTC(y, m - 1, d)).getUTCDay();
  return doctor.workingDays.map(Number).includes(weekday);
}

function resolveDoctorDateAvailability(params: {
  clinic: Clinic | undefined;
  doctor: Doctor | undefined;
  doctorPlan: AvailabilityPlan | undefined;
  clinicPlan: AvailabilityPlan | undefined;
  dateKey: string;
}): ResolvedAvailability {
  const { clinic, doctor, doctorPlan, clinicPlan, dateKey } = params;
  const [y, m, d] = dateKey.split("-").map(Number);
  const weekday = y && m && d ? new Date(Date.UTC(y, m - 1, d)).getUTCDay() : 1;
  const isSunday = weekday === 0;

  if (doctorPlan?.status) {
    return {
      status: doctorPlan.status,
      returnDate: doctorPlan.returnDate || "",
      note: doctorPlan.note || "",
      bookable: BOOKABLE_STATUSES.has(doctorPlan.status) && isDoctorScheduledOnDate(doctor, dateKey)
    };
  }
  if (clinicPlan?.status && !BOOKABLE_STATUSES.has(clinicPlan.status)) {
    return {
      status: clinicPlan.status,
      returnDate: clinicPlan.returnDate || "",
      note: clinicPlan.note || "",
      bookable: false
    };
  }
  if (clinic?.sundayClosed === true && isSunday && !BOOKABLE_STATUSES.has(clinicPlan?.status || "")) {
    return { status: "HOSPITAL_CLOSED", returnDate: "", note: "Closed on Sunday", bookable: false };
  }
  if (!isDoctorScheduledOnDate(doctor, dateKey)) {
    return { status: "UNAVAILABLE", returnDate: "", note: "Doctor is not scheduled on this day", bookable: false };
  }
  if (
    dateKey === todayKey() &&
    doctor?.currentLocationStatus &&
    doctor.currentLocationStatus !== "NOT_UPDATED" &&
    !BOOKABLE_STATUSES.has(doctor.currentLocationStatus)
  ) {
    return { status: doctor.currentLocationStatus, returnDate: "", note: "", bookable: false };
  }
  if (clinicPlan?.status) {
    return {
      status: clinicPlan.status,
      returnDate: clinicPlan.returnDate || "",
      note: clinicPlan.note || "",
      bookable: BOOKABLE_STATUSES.has(clinicPlan.status)
    };
  }
  return { status: "IN_CLINIC", returnDate: "", note: "", bookable: true };
}

function statusLabel(status?: string): string {
  switch (status) {
    case "IN_CLINIC":
    case "IN_TOWN":
      return "In Clinic";
    case "AVAILABLE_FOR_BOOKINGS":
      return "Available for Bookings";
    case "OUT_OF_TOWN":
      return "Out of Town";
    case "ON_LEAVE":
      return "On Leave";
    case "TEMPORARILY_UNAVAILABLE":
      return "Temporarily Unavailable";
    case "HOSPITAL_CLOSED":
      return "Clinic Closed";
    case "UNAVAILABLE":
      return "Unavailable";
    case "NOT_UPDATED":
      return "Schedule Open";
    default:
      return (status || "In Clinic").replaceAll("_", " ");
  }
}

function statusTone(status?: string): "ok" | "warn" | "off" {
  if (!status || status === "NOT_UPDATED" || BOOKABLE_STATUSES.has(status)) return "ok";
  if (status === "TEMPORARILY_UNAVAILABLE") return "warn";
  return "off";
}

function consultationLabel(status?: string): string {
  switch (status) {
    case "IN_PROGRESS":
      return "Consultation running";
    case "PAUSED":
      return "Consultation paused";
    case "FINISHED":
      return "Session finished";
    default:
      return "Consultation not started";
  }
}

const clean = (s: string) => s.trim().replace(/\s+/g, " ");
const whatsappHref = (num?: string) => {
  const digits = String(num || "").replace(/\D/g, "");
  if (!digits) return "";
  const formatted = digits.length === 10 ? "91" + digits : digits;
  return "https://wa.me/" + formatted;
};

export default function App() {
  const [ready, setReady] = useState(false);
  const [uid, setUid] = useState("");
  const [error, setError] = useState("");
  const [syncWarning, setSyncWarning] = useState("");
  const [syncRetrying, setSyncRetrying] = useState(false);
  const [syncRetryVersion, setSyncRetryVersion] = useState(0);
  const [blockedTitle, setBlockedTitle] = useState("Licence verification required");
  const requestedClinicId = useState(() => new URLSearchParams(window.location.search).get("clinicId")?.trim() || "")[0];
  const [clinics, setClinics] = useState<Clinic[]>([]);
  const [clinicsLoaded, setClinicsLoaded] = useState(false);
  const clinic = requestedClinicId
    ? clinics.find(item => item.id === requestedClinicId)
    : clinics.length === 1 ? clinics[0] : undefined;
  const clinicId = clinic?.id || "";

  useEffect(() => {
    document.documentElement.dataset.theme = clinic?.themeId || "teal";
    return () => {
      delete document.documentElement.dataset.theme;
    };
  }, [clinic?.themeId]);

  const [doctors, setDoctors] = useState<Doctor[]>([]);
  const [doctorsLoaded, setDoctorsLoaded] = useState(false);
  const [doctorError, setDoctorError] = useState("");
  const [doctorId, setDoctorId] = useState("");
  const selectedDoctor = doctors.find(d => d.id === doctorId);

  const [doctorPlans, setDoctorPlans] = useState<Record<string, AvailabilityPlan>>({});
  const [clinicPlans, setClinicPlans] = useState<Record<string, AvailabilityPlan>>({});
  const [date, setDate] = useState(todayKey());
  const [restAvailability, setRestAvailability] = useState<ResolvedAvailability | null>(null);
  const [availabilityLoaded, setAvailabilityLoaded] = useState(false);
  const [availabilityError, setAvailabilityError] = useState("");

  const [name, setName] = useState("");
  const [mobile, setMobile] = useState("");
  const [village, setVillage] = useState("");
  const [family, setFamily] = useState(false);
  const [booking, setBooking] = useState<Booking | null>(null);
  const [appointment, setAppointment] = useState<Appointment | null>(null);
  const [myAppointments, setMyAppointments] = useState<Appointment[]>([]);
  const [busy, setBusy] = useState(false);
  const [actionBusyId, setActionBusyId] = useState("");

  async function retryLiveSync() {
    if (!auth?.currentUser || syncRetrying) return;
    setSyncRetrying(true);
    setSyncWarning("");
    try {
      const user = auth.currentUser;
      const token = await user.getIdToken(true);
      const outcome = await verifyPwaSessionWithApi({
        clinicApiUrl: CLINIC_API_URL,
        idToken: token,
        projectId: firebaseConfig.projectId || ""
      });
      if (outcome.kind === "refresh") {
        await signInWithCustomToken(auth, outcome.customToken);
      } else if (outcome.kind === "active") {
        setUid(user.uid);
        setReady(true);
      } else if (!outcome.temporary) {
        setReady(false);
        setBlockedTitle(outcome.title);
        setError(outcome.message);
      } else {
        throw new Error(outcome.message);
      }
      setSyncRetryVersion(value => value + 1);
      setSyncWarning("");
    } catch (e) {
      setSyncWarning(e instanceof Error ? e.message : "Live sync could not reconnect. Please retry.");
    } finally {
      setSyncRetrying(false);
    }
  }

  // 1. Firebase Auth + Licensed Session Claim
  useEffect(() => {
    if (!auth) return;
    let disposed = false;
    const verifySession = async (user: import("firebase/auth").User) => {
      try {
        const token = await user.getIdToken();
        const outcome = await verifyPwaSessionWithApi({
          clinicApiUrl: CLINIC_API_URL,
          idToken: token,
          projectId: firebaseConfig.projectId || ""
        });
        if (disposed) return;
        if (outcome.kind === "refresh") {
          await signInWithCustomToken(auth!, outcome.customToken);
          return;
        }
        if (outcome.kind === "blocked") {
          setReady(false);
          setBlockedTitle(outcome.title);
          setError(outcome.message);
          return;
        }
        setUid(user.uid);
        setError("");
        setBlockedTitle("Licence verification required");
        setReady(true);
      } catch (e) {
        if (!disposed) {
          setReady(false);
          setBlockedTitle("Licence verification required");
          setError(e instanceof Error ? e.message : "Clinic licence verification failed. Please retry.");
        }
      }
    };
    const unsubAuth = onAuthStateChanged(auth, user => {
      if (user) {
        void verifySession(user);
      } else {
        setReady(false);
        setUid("");
        signInAnonymously(auth!).catch(e => {
          setBlockedTitle("Connection unavailable");
          setError(e instanceof Error ? e.message : "Could not start a patient session.");
        });
      }
    });
    return () => {
      disposed = true;
      unsubAuth();
    };
  }, []);

  // Periodic token/session refresh
  useEffect(() => {
    if (!ready || !auth?.currentUser) return;
    const timer = window.setInterval(async () => {
      const user = auth?.currentUser;
      if (!user) return;
      try {
        const outcome = await verifyPwaSessionWithApi({
          clinicApiUrl: CLINIC_API_URL,
          idToken: await user.getIdToken(),
          projectId: firebaseConfig.projectId || ""
        });
        if (outcome.kind === "refresh") {
          await signInWithCustomToken(auth!, outcome.customToken);
        } else if (outcome.kind === "blocked" && !outcome.temporary) {
          setReady(false);
          setBlockedTitle(outcome.title);
          setError(outcome.message);
        } else if (outcome.kind === "blocked") {
          setSyncWarning(outcome.message);
        }
      } catch (e) {
        // Keep the booking screen available during temporary licence API/network failures.
        setSyncWarning(e instanceof Error ? e.message : "Clinic connection temporarily unavailable. Live sync will retry.");
      }
    }, 10 * 60 * 1000);
    return () => window.clearInterval(timer);
  }, [ready]);

  // 2. Resolve patient-facing clinic profile through Firebase Callable Functions.
  // This keeps public clinic discovery out of the legacy Cloudflare data API.
  useEffect(() => {
    if (!ready || !auth?.currentUser || !app) return;
    let disposed = false;

    const loadClinicProfile = async () => {
      try {
        const functions = getFunctions(app!, env.VITE_FUNCTIONS_REGION || "asia-south1");
        if (requestedClinicId) {
          const lookup = httpsCallable<{ clinicId: string }, { clinic: Clinic }>(functions, "getPatientClinicProfile");
          const result = await lookup({ clinicId: requestedClinicId });
          const row = result.data?.clinic;
          const rows = row && row.active === true ? [row] : [];
          if (!disposed) {
            setClinics(rows);
            setClinicsLoaded(true);
            setError(rows.length ? "" : "The clinic link is invalid, or this clinic is inactive. Please contact the clinic.");
          }
        } else {
          const lookup = httpsCallable<Record<string, never>, { clinics: Clinic[] }>(functions, "listPatientClinicProfiles");
          const result = await lookup({});
          const rows = (result.data?.clinics || []).filter(item => item.active === true);
          if (!disposed) {
            setClinics(rows);
            setClinicsLoaded(true);
            setError(rows.length ? "" : "No active clinic was found for this booking link.");
          }
        }
      } catch (e) {
        if (!disposed) {
          const code = (e as { code?: string })?.code || "";
          setClinics([]);
          setClinicsLoaded(true);
          setError(code === "functions/not-found"
            ? "The clinic link is invalid, or this clinic is inactive. Please contact the clinic."
            : e instanceof Error ? e.message : "Clinic profile unavailable. Please retry.");
        }
      }
    };
    void loadClinicProfile();

    return () => {
      disposed = true;
    };
  }, [ready, requestedClinicId]);

  // 3. Real-time Doctors directory subscription + REST fallback
  useEffect(() => {
    if (!clinicId || !ready || !auth?.currentUser) {
      setDoctors([]);
      setDoctorsLoaded(false);
      setDoctorError("");
      setDoctorId("");
      return;
    }
    let disposed = false;

    const loadDoctorsRest = async () => {
      try {
        const response = await fetch(
          CLINIC_API_URL + "/v1/clinics/" + encodeURIComponent(clinicId) + "/doctors",
          { headers: { Authorization: "Bearer " + (await auth!.currentUser!.getIdToken()) } }
        );
        if (!response.ok) throw new Error("Doctor directory unavailable (" + response.status + ").");
        const data = (await response.json()) as { doctors: Doctor[] };
        const activeDocs = sortDoctorsWithDoctor1First((data.doctors || []).filter(d => d.active === true && d.isRemoved !== true));
        if (!disposed) {
          setDoctors(activeDocs);
          setDoctorsLoaded(true);
          setDoctorError("");
          setDoctorId(curr => (activeDocs.some(d => d.id === curr) ? curr : activeDocs[0]?.id || ""));
        }
      } catch (e) {
        if (!disposed) {
          setDoctorsLoaded(true);
          setDoctorError(e instanceof Error ? e.message : "Doctor directory unavailable.");
        }
      }
    };
    void loadDoctorsRest();

    if (!db) return () => { disposed = true; };
    const q = query(collection(db, "clinics", clinicId, "doctors"), where("active", "==", true));
    const unsub = onSnapshot(
      q,
      snap => {
        if (disposed) return;
        const rows = sortDoctorsWithDoctor1First(
          snap.docs
            .map(d => ({ id: d.id, ...(d.data() as Omit<Doctor, "id">) }))
            .filter(d => d.active === true && d.isRemoved !== true)
        );
        setDoctors(rows);
        setDoctorsLoaded(true);
        setDoctorError("");
        setDoctorId(curr => (rows.some(d => d.id === curr) ? curr : rows[0]?.id || ""));
      },
      error => {
        if (disposed) return;
        setSyncWarning(error?.code === "permission-denied"
          ? "Live doctor updates need a fresh licensed session. Retry live sync."
          : "Live doctor updates are temporarily unavailable. Retry live sync.");
      }
    );
    return () => {
      disposed = true;
      unsub();
    };
  }, [clinicId, ready, syncRetryVersion]);

  // 4. Real-time doctorAvailability & clinic availability listeners
  useEffect(() => {
    if (!clinicId || !ready || !db) {
      setDoctorPlans({});
      setClinicPlans({});
      return;
    }
    const unsubDocPlans = onSnapshot(
      query(collection(db, "clinics", clinicId, "doctorAvailability"), where("clinicId", "==", clinicId)),
      snap => {
        const next: Record<string, AvailabilityPlan> = {};
        snap.docs.forEach(d => {
          next[d.id] = { id: d.id, ...(d.data() as AvailabilityPlan) };
        });
        setDoctorPlans(next);
      },
      error => {
        setSyncWarning(error?.code === "permission-denied"
          ? "Live doctor availability needs session recovery. Retry live sync."
          : "Live doctor availability is temporarily unavailable. Retry live sync.");
      }
    );
    const unsubClinicPlans = onSnapshot(
      query(collection(db, "clinics", clinicId, "availability"), where("clinicId", "==", clinicId)),
      snap => {
        const next: Record<string, AvailabilityPlan> = {};
        snap.docs.forEach(d => {
          next[d.id] = { id: d.id, dateKey: d.id, ...(d.data() as AvailabilityPlan) };
        });
        setClinicPlans(next);
      },
      error => {
        setSyncWarning(error?.code === "permission-denied"
          ? "Live clinic availability needs session recovery. Retry live sync."
          : "Live clinic availability is temporarily unavailable. Retry live sync.");
      }
    );
    return () => {
      unsubDocPlans();
      unsubClinicPlans();
    };
  }, [clinicId, ready, syncRetryVersion]);

  // 5. Real-time patient's own appointments listener
  useEffect(() => {
    if (!clinicId || !ready || !uid || !db) {
      setMyAppointments([]);
      return;
    }
    const q = query(collection(db, "clinics", clinicId, "appointments"), where("bookedByUid", "==", uid));
    const unsub = onSnapshot(
      q,
      snap => {
        const rows = snap.docs
          .map(d => ({ id: d.id, ...(d.data() as Appointment) }))
          .sort((a, b) => (b.operatingDate + String(b.queueNumber).padStart(4, "0")).localeCompare(a.operatingDate + String(a.queueNumber).padStart(4, "0")));
        setMyAppointments(rows);
      },
      error => {
        setSyncWarning(error?.code === "permission-denied"
          ? "Your booking updates need a fresh licensed session. Retry live sync."
          : "Your booking updates are temporarily unavailable. Retry live sync.");
      }
    );
    return () => unsub();
  }, [clinicId, ready, uid, syncRetryVersion]);

  // Sync live appointment for active booking confirmation card
  useEffect(() => {
    if (!booking?.appointmentId) {
      setAppointment(null);
      return;
    }
    const matched = myAppointments.find(a => a.id === booking.appointmentId);
    if (matched) setAppointment(matched);
  }, [booking?.appointmentId, myAppointments]);

  // REST check for selected doctor & date (exact server parity + fallback)
  useEffect(() => {
    setRestAvailability(null);
    setAvailabilityLoaded(false);
    setAvailabilityError("");
    if (!clinicId || !doctorId || !date || !ready || !auth?.currentUser) return;
    let disposed = false;
    const refresh = async () => {
      try {
        const response = await fetch(
          CLINIC_API_URL +
            "/v1/clinics/" +
            encodeURIComponent(clinicId) +
            "/doctors/" +
            encodeURIComponent(doctorId) +
            "/availability/" +
            encodeURIComponent(date),
          { headers: { Authorization: "Bearer " + (await auth!.currentUser!.getIdToken()) } }
        );
        if (!response.ok) throw new Error("Availability check unavailable (" + response.status + ").");
        const data = (await response.json()) as { availability: ResolvedAvailability | null };
        if (!disposed) {
          setRestAvailability(data.availability);
          setAvailabilityLoaded(true);
          setAvailabilityError("");
        }
      } catch (e) {
        if (!disposed) {
          setAvailabilityError(e instanceof Error ? e.message : "Availability unavailable.");
        }
      }
    };
    void refresh();
    const timer = window.setInterval(() => void refresh(), 20000);
    return () => {
      disposed = true;
      window.clearInterval(timer);
    };
  }, [clinicId, doctorId, date, ready]);

  // Computed resolved availability combining live Firestore snapshot + REST check
  const localResolved = useMemo(() => {
    return resolveDoctorDateAvailability({
      clinic,
      doctor: selectedDoctor,
      doctorPlan: selectedDoctor ? doctorPlans[`${selectedDoctor.id}__${date}`] : undefined,
      clinicPlan: clinicPlans[date],
      dateKey: date
    });
  }, [clinic, selectedDoctor, doctorPlans, clinicPlans, date]);

  const effectiveAvailability: ResolvedAvailability = useMemo(() => {
    if (Object.keys(doctorPlans).length > 0 || Object.keys(clinicPlans).length > 0 || !restAvailability) {
      return localResolved;
    }
    return restAvailability;
  }, [doctorPlans, clinicPlans, restAvailability, localResolved]);

  const upcomingDays = useMemo(() => {
    const base = todayKey();
    return Array.from({ length: 14 }, (_, idx) => {
      const dk = addDays(base, idx);
      const resolved = resolveDoctorDateAvailability({
        clinic,
        doctor: selectedDoctor,
        doctorPlan: selectedDoctor ? doctorPlans[`${selectedDoctor.id}__${dk}`] : undefined,
        clinicPlan: clinicPlans[dk],
        dateKey: dk
      });
      return { dateKey: dk, ...formatDateChip(dk), resolved };
    });
  }, [clinic, selectedDoctor, doctorPlans, clinicPlans]);

  const unavailable = !doctorsLoaded || !selectedDoctor || !effectiveAvailability.bookable || (!availabilityLoaded && Boolean(availabilityError));

  const upiUri = useMemo(() => {
    if (!clinic?.upiId || !clinic.minAdvanceInr) return "";
    const params = new URLSearchParams({
      pa: clinic.upiId,
      pn: clinic.upiPayeeName || clinic.clinicName,
      am: Number(clinic.minAdvanceInr).toFixed(2),
      cu: "INR",
      tn: "Clinic advance " + date
    });
    return "upi://pay?" + params.toString();
  }, [clinic, date]);

  async function submitBooking() {
    setError("");
    if (!clinic || !selectedDoctor || !auth?.currentUser) return;
    const normalizedName = clean(name);
    const normalizedMobile = mobile;
    if (normalizedName.length < 2 || normalizedName.length > 80) return setError("Enter the patient's full name.");
    if (!/^[6-9]\d{9}$/.test(normalizedMobile)) return setError("Enter a valid 10-digit Indian mobile number.");
    if (clean(village).length < 2) return setError("Enter the village or town.");
    if (unavailable) return setError("Online booking is unavailable for this doctor on " + date + ".");
    setBusy(true);
    try {
      const response = await fetch(CLINIC_API_URL + "/v1/bookings/online", {
        method: "POST",
        headers: {
          Authorization: "Bearer " + (await auth.currentUser.getIdToken()),
          "Content-Type": "application/json"
        },
        body: JSON.stringify({
          clinicId,
          doctorId: selectedDoctor.id,
          operatingDate: date,
          patientName: normalizedName,
          mobileNumber: normalizedMobile,
          villageOrTown: clean(village),
          mobileOwnership: family ? "FAMILY_MEMBER" : "PATIENT_OWN",
          requestId: crypto.randomUUID()
        })
      });
      const result = (await response.json()) as { booking?: Booking; error?: string };
      if (!response.ok || !result.booking) throw new Error(result.error || "Booking could not be completed.");
      setBooking(result.booking);
    } catch (e) {
      setError(e instanceof Error ? e.message : "Booking could not be completed. Please try again.");
    } finally {
      setBusy(false);
    }
  }

  async function markPaymentInitiated(appointmentId: string) {
    if (!db || !clinicId || !appointmentId) return;
    setActionBusyId(appointmentId);
    try {
      await updateDoc(doc(db, "clinics", clinicId, "appointments", appointmentId), {
        paymentStatus: "INITIATED",
        paymentMethod: "UPI",
        updatedAt: serverTimestamp()
      });
    } catch (e) {
      setError(e instanceof Error ? e.message : "Could not record payment initiation.");
    } finally {
      setActionBusyId("");
    }
  }

  async function cancelWaitingAppointment(appointmentId: string) {
    if (!db || !clinicId || !appointmentId) return;
    setActionBusyId(appointmentId);
    try {
      await updateDoc(doc(db, "clinics", clinicId, "appointments", appointmentId), {
        queueStatus: "CANCELLED",
        cancelledAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      });
    } catch (e) {
      setError(e instanceof Error ? e.message : "Could not cancel appointment.");
    } finally {
      setActionBusyId("");
    }
  }

  if (!configured) {
    return (
      <main className="shell">
        <section className="panel">
          <p className="eyebrow">CLINICQUEUE</p>
          <h1>Patient booking</h1>
          <p>Firebase Web App configuration is required before running this PWA.</p>
        </section>
      </main>
    );
  }

  if (!ready) {
    return (
      <main className="shell">
        <section className="panel">
          <p className="eyebrow">CLINICQUEUE LICENSED</p>
          <h1>{error ? blockedTitle : "Connecting to clinic…"}</h1>
          {error && <div className="alert" role="alert">{error}</div>}
      {syncWarning && (
        <div className="alert" role="status">
          {syncWarning}{" "}
          <button type="button" className="secondary" disabled={syncRetrying} onClick={() => void retryLiveSync()}>
            {syncRetrying ? "Reconnecting…" : "Retry live sync"}
          </button>
        </div>
      )}
          <button
            className="primary"
            onClick={() => {
              setError("");
              if (auth?.currentUser) {
                void auth.currentUser
                  .getIdToken(true)
                  .then(token =>
                    verifyPwaSessionWithApi({
                      clinicApiUrl: CLINIC_API_URL,
                      idToken: token,
                      projectId: firebaseConfig.projectId || ""
                    })
                  )
                  .then(async outcome => {
                    if (outcome.kind === "refresh") {
                      await signInWithCustomToken(auth!, outcome.customToken);
                    } else if (outcome.kind === "active") {
                      setUid(auth!.currentUser!.uid);
                      setBlockedTitle("Licence verification required");
                      setReady(true);
                    } else {
                      setBlockedTitle(outcome.title);
                      setError(outcome.message);
                    }
                  })
                  .catch(e => {
                    setBlockedTitle("Licence verification required");
                    setError(e instanceof Error ? e.message : "Licence verification failed.");
                  });
              } else if (auth) {
                signInAnonymously(auth).catch(e => {
                  setBlockedTitle("Connection unavailable");
                  setError(e instanceof Error ? e.message : "Could not start a patient session.");
                });
              }
            }}
          >
            Retry connection
          </button>
        </section>
      </main>
    );
  }

  return (
    <main className="shell">
      <header className="top clinic-header">
        <div className="clinic-brand-row">
          {clinic?.logoImageData ? (
            <img className="clinic-logo" src={clinic.logoImageData} alt={clinic.clinicName + " logo"} />
          ) : (
            <div className="clinic-logo-placeholder" aria-hidden="true">
              {(clinic?.clinicName || "C").slice(0, 1).toUpperCase()}
            </div>
          )}
          <div>
            <p className="eyebrow">{clinic ? "ONLINE PATIENT PORTAL" : "CLINICQUEUE"}</p>
            <h1>{clinic ? clinic.clinicName : "Clinic Queue"}</h1>
            <p className="sub">
              {clinic
                ? `${clinic.townOrCity}${clinic.address ? " · " + clinic.address : ""}`
                : "Live multi-doctor clinic queue & appointment booking"}
            </p>
          </div>
        </div>
        <span className="secure">Live sync</span>
      </header>

      {clinic && (
        <section className="panel clinic-info-card">
          <div className="clinic-details-grid">
            {clinic.workingHours && (
              <div className="info-chip">
                <span className="info-label">Hours</span>
                <strong>{clinic.workingHours}</strong>
              </div>
            )}
            <div className="info-chip">
              <span className="info-label">Working days</span>
              <strong>
                {clinic.workingDays && clinic.workingDays.length > 0
                  ? formatWorkingDays(clinic.workingDays)
                  : clinic.sundayClosed
                    ? "Mon – Sat (Closed Sunday)"
                    : "All days"}
              </strong>
            </div>
            {clinic.contactNumber && (
              <a className="contact-pill" href={"tel:" + clinic.contactNumber.replace(/\s+/g, "")}>
                Call: {clinic.contactNumber}
              </a>
            )}
            {clinic.whatsappNumber && (
              <a className="contact-pill whatsapp" href={whatsappHref(clinic.whatsappNumber)} target="_blank" rel="noopener noreferrer">
                WhatsApp: {clinic.whatsappNumber}
              </a>
            )}
            {clinic.email && (
              <a className="contact-pill" href={"mailto:" + clinic.email}>
                {clinic.email}
              </a>
            )}
          </div>
          {clinic.clinicInfo && <p className="clinic-about">{clinic.clinicInfo}</p>}
        </section>
      )}

      {error && <div className="alert" role="alert">{error}</div>}

      {!clinicsLoaded && (
        <section className="panel">
          <p className="muted">Loading clinic details…</p>
        </section>
      )}
      {clinicsLoaded && clinics.length === 0 && (
        <section className="panel">
          <div className="alert">This clinic has not been set up yet or is currently inactive. Please contact the clinic.</div>
        </section>
      )}
      {clinicsLoaded && clinics.length > 1 && (
        <section className="panel">
          <div className="alert">Multiple active clinic records detected. Online booking is paused until the clinic administrator keeps only the primary clinic active.</div>
        </section>
      )}

      {booking ? (
        <section className="panel success">
          <p className="eyebrow">BOOKING CONFIRMED</p>
          <h2>Your queue token</h2>
          <div className="token">{appointment?.queueLabel || booking.queueLabel || `Q-${booking.queueNumber}`}</div>
          {(appointment?.doctorName || selectedDoctor) && (
            <p>
              Doctor: <strong>{appointment?.doctorName || selectedDoctor?.name}</strong>
              {(appointment?.doctorSpecialization || selectedDoctor?.specialization)
                ? " · " + (appointment?.doctorSpecialization || selectedDoctor?.specialization)
                : ""}
            </p>
          )}
          <p>
            Date: <strong>{appointment?.operatingDate || date}</strong> · Reference: <strong>{booking.bookingRef}</strong>
          </p>
          <p>
            {booking.reused
              ? "We found your existing booking and reused its queue number."
              : "Your place in this doctor’s independent queue has been reserved."}
          </p>
          <div className="notice">
            Advance payment status: <strong>{appointment?.paymentStatus || "PENDING"}</strong>. Payment is optional to reserve your queue
            number; reception verifies all payments separately.
          </div>
          {appointment && (
            <p>
              Live queue status: <strong>{appointment.queueStatus.replaceAll("_", " ")}</strong>
              {selectedDoctor?.currentQueueNumber && selectedDoctor.currentQueueNumber > 0
                ? ` · Now consulting: Q-${selectedDoctor.currentQueueNumber}`
                : ""}
            </p>
          )}
          {clinic && Number(clinic.minAdvanceInr) > 0 && (
            <div className="payment">
              {clinic.upiQrImageData ? (
                <img
                  className="upi-qr-image"
                  src={clinic.upiQrImageData}
                  alt={"Uploaded UPI payment QR for " + (clinic.upiPayeeName || clinic.clinicName)}
                />
              ) : (
                <p className="muted">No UPI QR uploaded yet. You can settle payment at reception.</p>
              )}
              <div>
                <strong>Optional advance payment</strong>
                <p className="muted">
                  ₹{Number(clinic.minAdvanceInr).toLocaleString("en-IN")} to {clinic.upiPayeeName || clinic.clinicName}
                </p>
                {upiUri && (
                  <a
                    className="primary link-button"
                    href={upiUri}
                    onClick={() => {
                      if (booking.appointmentId && (appointment?.paymentStatus || "PENDING") === "PENDING") {
                        void markPaymentInitiated(booking.appointmentId);
                      }
                    }}
                  >
                    Pay advance using UPI
                  </a>
                )}
              </div>
            </div>
          )}
          <button
            className="secondary"
            onClick={() => {
              setBooking(null);
              setAppointment(null);
              setName("");
              setMobile("");
              setVillage("");
            }}
          >
            Book another patient
          </button>
        </section>
      ) : (
        clinic && (
          <>
            <section className="panel">
              <div className="step">
                <span>1</span>
                <div>
                  <h2>Choose your doctor</h2>
                  <p>Each doctor runs an independent queue and live schedule.</p>
                </div>
              </div>

              {!doctorsLoaded && <p className="muted">Loading clinic doctors…</p>}
              {doctorError && (
                <div className="alert" role="alert">
                  {doctorError} Retrying automatically.
                </div>
              )}
              {doctorsLoaded && !doctorError && doctors.length === 0 && (
                <div className="alert">No active doctors are currently available for booking. Please contact the clinic.</div>
              )}

              <div className="doctor-grid">
                {doctors.map(doc => {
                  const selected = doc.id === doctorId;
                  const tone = statusTone(doc.currentLocationStatus);
                  const currentTodayLabel =
                    doc.activeOperatingDate === todayKey() && doc.currentQueueNumber && doc.currentQueueNumber > 0
                      ? `Now consulting Q-${doc.currentQueueNumber}`
                      : consultationLabel(doc.consultationStatus);

                  return (
                    <button
                      type="button"
                      key={doc.id}
                      className={"doctor-card" + (selected ? " selected" : "")}
                      onClick={() => setDoctorId(doc.id)}
                    >
                      <div className="doctor-card-top">
                        {doc.photoImageData ? (
                          <img className="doctor-avatar" src={doc.photoImageData} alt={doc.name} />
                        ) : (
                          <div className="doctor-avatar placeholder" aria-hidden="true">
                            {doc.name.slice(0, 1).toUpperCase()}
                          </div>
                        )}
                        <div className="doctor-identity">
                          <div className="doctor-name-row">
                            <strong>{doc.name}</strong>
                            {(doc.doctorId === "DR001" || doc.id === "DR001" || doc.id === "legacy-primary") ? (
                              <span className="code-badge" style={{ background: "var(--brand)", color: "#fff", fontWeight: 700 }}>
                                Doctor No. 1 • Primary Doctor
                              </span>
                            ) : (
                              <span className="code-badge">
                                {(() => {
                                  const num = (doc.doctorId || doc.id).match(/^DR0*(\d+)$/i)?.[1];
                                  return num ? `Doctor No. ${parseInt(num, 10)}` : (doc.doctorId || doc.id);
                                })()}
                              </span>
                            )}
                          </div>
                          <p className="doctor-sub">
                            {[doc.designation, doc.specialization, doc.qualification].filter(Boolean).join(" · ") ||
                              "Consulting Doctor"}
                          </p>
                        </div>
                      </div>
                      <div className="doctor-meta-row">
                        <span className={"status-pill " + tone}>
                          Today: {statusLabel(doc.currentLocationStatus)}
                        </span>
                        <span className="live-chamber">{currentTodayLabel}</span>
                      </div>
                      {(doc.startTime || doc.workingDays) && (
                        <p className="doctor-schedule">
                          {formatWorkingDays(doc.workingDays)}
                          {doc.startTime && doc.endTime ? ` · ${doc.startTime}–${doc.endTime}` : ""}
                        </p>
                      )}
                      {doc.description && <p className="doctor-desc">{doc.description}</p>}
                    </button>
                  );
                })}
              </div>
            </section>

            {selectedDoctor && (
              <section className="panel">
                <div className="step">
                  <span>2</span>
                  <div>
                    <h2>Choose appointment date</h2>
                    <p>Availability shown is specific to {selectedDoctor.name}.</p>
                  </div>
                </div>

                <div className="date-strip" role="listbox" aria-label="Upcoming dates">
                  {upcomingDays.map(item => {
                    const active = item.dateKey === date;
                    const tone = item.resolved.bookable ? "open" : "closed";
                    return (
                      <button
                        type="button"
                        key={item.dateKey}
                        className={`date-tile ${tone}${active ? " active" : ""}`}
                        onClick={() => setDate(item.dateKey)}
                      >
                        <span className="tile-dow">{item.dow}</span>
                        <strong className="tile-day">{item.day}</strong>
                        <span className="tile-month">{item.month}</span>
                        <span className="tile-state">{item.resolved.bookable ? "Open" : "Off"}</span>
                      </button>
                    );
                  })}
                </div>

                <label>
                  Or pick any date
                  <input type="date" min={todayKey()} value={date} onChange={e => setDate(e.target.value)} />
                </label>

                {effectiveAvailability.bookable ? (
                  <div className="notice">
                    <strong>{selectedDoctor.name}</strong> is <strong>{statusLabel(effectiveAvailability.status)}</strong> on{" "}
                    <strong>{date}</strong>. Booking assigns a sequential token in this doctor’s queue.
                  </div>
                ) : (
                  <div className="alert">
                    <strong>{selectedDoctor.name}</strong> is marked{" "}
                    <strong>{statusLabel(effectiveAvailability.status)}</strong> on <strong>{date}</strong>.
                    {effectiveAvailability.returnDate ? ` Expected return: ${effectiveAvailability.returnDate}.` : ""}
                    {effectiveAvailability.note ? ` (${effectiveAvailability.note})` : ""} Please choose an open date or another doctor.
                  </div>
                )}
              </section>
            )}

            <section className="panel">
              <div className="step">
                <span>3</span>
                <div>
                  <h2>Patient details</h2>
                  <p>Use “family member” when booking for another person.</p>
                </div>
              </div>
              <label>
                Patient full name
                <input
                  value={name}
                  onChange={e => setName(e.target.value)}
                  placeholder="Enter patient name"
                  maxLength={80}
                />
              </label>
              <label>
                Mobile number
                <input
                  value={mobile}
                  onChange={e => setMobile(e.target.value.replace(/\D/g, "").slice(0, 10))}
                  type="tel"
                  inputMode="numeric"
                  autoComplete="tel"
                  maxLength={10}
                  pattern="[6-9][0-9]{9}"
                  placeholder="Enter 10-digit mobile number"
                />
              </label>
              <label>
                Village / town
                <input
                  value={village}
                  onChange={e => setVillage(e.target.value)}
                  placeholder="Enter village or town"
                  maxLength={80}
                />
              </label>
              <label className="check">
                <input type="checkbox" checked={family} onChange={e => setFamily(e.target.checked)} />
                Booking for a family member using this mobile number
              </label>
            </section>

            <section className="panel">
              <div className="step">
                <span>4</span>
                <div>
                  <h2>Clinic UPI payment & confirm</h2>
                  <p>Payment is optional; your queue token is reserved immediately.</p>
                </div>
              </div>
              {clinic.upiQrImageData ? (
                <div className="payment">
                  <img
                    className="upi-qr-image"
                    src={clinic.upiQrImageData}
                    alt={"Uploaded UPI payment QR for " + (clinic.upiPayeeName || clinic.clinicName)}
                  />
                  <div>
                    <strong>{clinic.upiPayeeName || clinic.clinicName}</strong>
                    <p className="muted">UPI ID: {clinic.upiId || "Not configured"}</p>
                    <p className="muted">Suggested advance: ₹{Number(clinic.minAdvanceInr || 0).toLocaleString("en-IN")}</p>
                    {upiUri && (
                      <a className="secondary link-button" href={upiUri}>
                        Open UPI app
                      </a>
                    )}
                  </div>
                </div>
              ) : (
                <div className="notice">No UPI QR image has been uploaded yet. You can pay directly at reception.</div>
              )}

              <button
                className="primary full-width"
                disabled={busy || unavailable || !name.trim() || !mobile.trim() || !village.trim()}
                onClick={submitBooking}
              >
                {busy ? "Issuing queue token…" : "Confirm booking and get queue token"}
              </button>
            </section>
          </>
        )
      )}

      {myAppointments.length > 0 && (
        <section className="panel">
          <div className="step">
            <span>✓</span>
            <div>
              <h2>Your live bookings</h2>
              <p>Updates automatically as reception and your doctor progress the queue.</p>
            </div>
          </div>
          <div className="bookings-list">
            {myAppointments.map(appt => {
              const docObj = doctors.find(d => d.id === appt.doctorId);
              const isActionBusy = Boolean(appt.id && actionBusyId === appt.id);
              return (
                <article key={appt.id || appt.bookingRef} className="booking-item">
                  <div className="booking-item-top">
                    <span className="token-mini">{appt.queueLabel || `Q-${appt.queueNumber}`}</span>
                    <div>
                      <strong>{appt.patientName}</strong>
                      <p className="muted small">
                        {appt.operatingDate} · {appt.doctorName || "Unassigned"}
                        {appt.bookingRef ? ` · ${appt.bookingRef}` : ""}
                      </p>
                    </div>
                    <span className={"status-pill " + (appt.queueStatus === "COMPLETED" || appt.queueStatus === "IN_CONSULTATION" ? "ok" : appt.queueStatus === "CANCELLED" ? "off" : "warn")}>
                      {appt.queueStatus.replaceAll("_", " ")}
                    </span>
                  </div>
                  <div className="booking-item-meta">
                    <span>Payment: <strong>{appt.paymentStatus}</strong></span>
                    {docObj && docObj.activeOperatingDate === appt.operatingDate && docObj.currentQueueNumber ? (
                      <span>Chamber now at: <strong>Q-{docObj.currentQueueNumber}</strong></span>
                    ) : null}
                  </div>
                  {appt.id && appt.queueStatus === "WAITING" && (
                    <div className="booking-actions">
                      {appt.paymentStatus === "PENDING" && upiUri && (
                        <button
                          type="button"
                          className="secondary small-btn"
                          disabled={isActionBusy}
                          onClick={() => void markPaymentInitiated(appt.id!)}
                        >
                          Mark UPI Initiated
                        </button>
                      )}
                      <button
                        type="button"
                        className="danger-btn small-btn"
                        disabled={isActionBusy}
                        onClick={() => void cancelWaitingAppointment(appt.id!)}
                      >
                        Cancel booking
                      </button>
                    </div>
                  )}
                </article>
              );
            })}
          </div>
        </section>
      )}

      <footer className="site-footer">
        ClinicQueue • Patient details are shared only with {clinic?.clinicName || "your clinic"} to manage your visit.
        <span className="developer-credit">
          Developer: <a href="https://www.svanamsofts.com" target="_blank" rel="noopener noreferrer">www.svanamsofts.com</a> — Vijayapura
        </span>
      </footer>
    </main>
  );
}
