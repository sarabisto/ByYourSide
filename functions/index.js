/**
 * Import function triggers from their respective submodules:
 *
 * const {onCall} = require("firebase-functions/v2/https");
 * const {onDocumentWritten} = require("firebase-functions/v2/firestore");
 *
 * See a full list of supported triggers at https://firebase.google.com/docs/functions
 */

const {onSchedule} = require("firebase-functions/v2/scheduler");
const {onRequest} = require("firebase-functions/v2/https");
const {setGlobalOptions} = require("firebase-functions/v2");
const logger = require("firebase-functions/logger");

// For cost control, you can set the maximum number of containers that can be
// running at the same time. This helps mitigate the impact of unexpected
// traffic spikes by instead downgrading performance. This limit is a
// per-function limit. You can override the limit for each function using the
// `maxInstances` option in the function's options, e.g.
// `onRequest({ maxInstances: 5 }, (req, res) => { ... })`.
// NOTE: setGlobalOptions does not apply to functions using the v1 API. V1
// functions should each use functions.runWith({ maxInstances: 10 }) instead.
// In the v1 API, each function can only serve one request per container, so
// this will be the maximum concurrent request count.
setGlobalOptions({
  maxInstances: 10,
  region: "europe-west1", // o la tua regione preferita
});

// Create and deploy your first functions
// https://firebase.google.com/docs/functions/get-started

// exports.helloWorld = onRequest((request, response) => {
//   logger.info("Hello logs!", {structuredData: true});
//   response.send("Hello from Firebase!");
// });

const admin = require("firebase-admin");
admin.initializeApp();
const db = admin.firestore();


exports.checkActivityDeadlines = onSchedule(
    {
      schedule: "0 0 * * *", 
      timeZone: "Europe/Rome",
    },
    async () => {
      console.log("=== INIZIO CONTROLLO SCADENZE ===");
      
      try {
        // APPROCCIO SEMPLICE: Prendi TUTTE le attività non completate
        const activitiesSnapshot = await db.collection("activities")
            .where("isCompleted", "==", false)
            .where("deadlineNotificationSent", "==", false)
            .get();

        console.log(`Attività da controllare: ${activitiesSnapshot.size}`);
        
        const now = new Date();
        const today = formatDate(now);
        let notifiedCount = 0;

        for (const doc of activitiesSnapshot.docs) {
          const activity = doc.data();
          const scheduledDate = activity.scheduledDate;
          console.log(`Controllo attività: ${activity.title} (scheduledDate: ${scheduledDate ? scheduledDate : "nessuna"})`);
          console.log(`Ora attuale: ${formatDate(now)}`);
          
          // Se scheduledTime esiste ed è passata
          if (scheduledDate && isDateExpired(scheduledDate, today)) {
            console.log(`ATTIVITÀ SCADUTA: ${activity.title}`);
            
            const userRef = db.collection("users")
              .where("email", "==", activity.userId);
            
            const userSnapshot = await userRef.get();
            if (!userSnapshot.empty) {
              const userDoc = userSnapshot.docs[0];
              const userData = userDoc.data();
              
              const nome = userData.name || "Nome non disponibile";
              const cognome = userData.surname || "Cognome non disponibile";

              // Crea notifica
              await db.collection("notifications").add({
                userId: activity.caregiverId || "unknown",
                title: "Attività scaduta",
                body: `L'utente ${nome} ${cognome} non ha completato l'attività "${activity.title}" entro la data prevista (${scheduledDate}).`,
                read: false,
                timestamp: new Date(),
              });

              // Marca come notificata
              await doc.ref.update({
                deadlineNotificationSent: true,
              });
              
              notifiedCount++;
            }else{
              console.log(`Utente non trovato per l'attività: ${activity.title}`);
            }
          }
        }

        console.log(`=== FINE: ${notifiedCount} notifiche inviate ===`);
        
      } catch (error) {
        console.error("ERRORE:", error.message);
      } 
    }
);

function formatDate(date) {
  const day = date.getDate().toString().padStart(2, '0');
  const month = (date.getMonth() + 1).toString().padStart(2, '0');
  const year = date.getFullYear();
  
  return `${day}/${month}/${year}`;
}

function isDateExpired(scheduledDate, today) {
  const [scheduledDay, scheduledMonth, scheduledYear] = scheduledDate.split('/').map(Number);
  const [todayDay, todayMonth, todayYear] = today.split('/').map(Number);
  
  const scheduled = new Date(scheduledYear, scheduledMonth - 1, scheduledDay);
  const current = new Date(todayYear, todayMonth - 1, todayDay);
  
  return scheduled <= current;
}