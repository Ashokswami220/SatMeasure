import { initializeApp } from "https://www.gstatic.com/firebasejs/11.1.0/firebase-app.js";
import { getAuth, GoogleAuthProvider } from "https://www.gstatic.com/firebasejs/11.1.0/firebase-auth.js";
import { getFirestore } from "https://www.gstatic.com/firebasejs/11.1.0/firebase-firestore.js";
import { getFunctions } from "https://www.gstatic.com/firebasejs/11.1.0/firebase-functions.js";

const firebaseConfig = {
  apiKey: "AIzaSyDoZhOs5HuvAJHVQVcdRKL0D-WMdTNQLZ8",
  authDomain: "satmeasure.firebaseapp.com",
  projectId: "satmeasure",
  storageBucket: "satmeasure.firebasestorage.app",
  messagingSenderId: "322332255373",
  appId: "1:322332255373:web:435e90b2efa4874ce46ec4",
};

export const SUPER_ADMIN_EMAIL = "swamiashok2228@gmail.com";
export const app = initializeApp(firebaseConfig);
export const auth = getAuth(app);
export const googleProvider = new GoogleAuthProvider();
export const db = getFirestore(app);
export const functions = getFunctions(app, "asia-south2");
