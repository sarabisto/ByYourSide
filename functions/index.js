/**
 * Import function triggers from their respective submodules:
 *
 * const {onCall} = require("firebase-functions/v2/https");
 * const {onDocumentWritten} = require("firebase-functions/v2/firestore");
 *
 * See a full list of supported triggers at https://firebase.google.com/docs/functions
 */

const {onSchedule} = require("firebase-functions/v2/scheduler");
const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const {onDocumentWritten} = require("firebase-functions/v2/firestore");
//const {onRequest} = require("firebase-functions/v2/https");
const {setGlobalOptions} = require("firebase-functions/v2");
const logger = require("firebase-functions/logger");
const {onRequest, onCall, HttpsError} = require("firebase-functions/v2/https");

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

exports.sendChatNotification = onDocumentCreated(
  {
    document: "chats/{chatId}/messages/{messageId}",
    region: "europe-west1", // o la tua regione
  },
  async (event) => {
    console.log("NUOVO MESSAGGIO RILEVATO - INIZIO NOTIFICA");

    const snapshot = event.data;
    if (!snapshot) {
      console.error("Nessun dato nel documento");
      return;
    }

    const message = snapshot.data();
    const chatId = event.params.chatId;

    // Evita di inviare notifiche per i messaggi già notificati
    if (message.notificationSent === true) {
      console.log("Notifica già inviata per questo messaggio");
      return;
    }

    try {
      const userIds = chatId.split('_');
      const recipientId = userIds[0] === message.senderId ? userIds[1] : userIds[0];

      console.log(`Nuovo messaggio da ${message.senderId} a ${recipientId}`);

      // Recupera i dati del destinatario
      const userSnapshot = await admin.firestore()
        .collection("users")
        .where("email", "==", recipientId)
        .get();

      if (userSnapshot.empty) {
        console.error("Utente destinatario non trovato:", recipientId);
        return;
      }

      const userDoc = userSnapshot.docs[0];
      const userData = userDoc.data();
      const recipientToken = userData.token;

      console.log("Token FCM del destinatario:", recipientToken);

      if (!recipientToken) {
        console.error("Token FCM non trovato per:", recipientId);
        return;
      }

      // Recupera il nome del mittente
      let senderName = message.nome || "User";
      if (!message.nome) {
        const senderSnapshot = await admin.firestore()
          .collection("users")
          .where("email", "==", message.senderId)
          .get();

        if (!senderSnapshot.empty) {
          const senderData = senderSnapshot.docs[0].data();
          senderName = `${senderData.name || ""} ${senderData.surname || ""}`.trim() || "User";
        }
      }

      console.log("Nome del mittente:", senderName);

      // Prepara il payload della notifica
      const payload = {
        notification: {
          title: senderName,
          body: message.text.length > 50 ? 
                message.text.substring(0, 50) + "..." : message.text,
        },
        data: {
          chatId: chatId,
          senderId: message.senderId,
          type: "CHAT_MESSAGE",
          title: senderName, // Backup per il titolo
          body: message.text // Backup per il body
        },
        android: {
          priority: "high" // Priorità alta per Android
        },
        token: recipientToken,
      }

      // Invia la notifica
      const response = await admin.messaging().send(payload);
      console.log("Notifica inviata con successo:", response);

      // Aggiorna il messaggio come "notifica inviata"
      await snapshot.ref.update({
          notificationSent: true,
      });

      console.log("Messaggio marcato come notificato");

      return response;

    } catch (error) {
      console.error("Errore nell'invio della notifica:", error);
      return;
    }
  }
);

exports.revokeTokens = onCall(
  { region: "europe-west1" },
  async (request) => {
    // Deve essere autenticato
    if (!request.auth) {
      throw new HttpsError("unauthenticated", "Login richiesto.");
    }

    const callerUid = request.auth.uid;
    const targetUid = request.data?.uid;

    // Permetti all’utente di revocare SOLO i propri token
    if (!targetUid || targetUid !== callerUid) {
      throw new HttpsError("permission-denied", "UID non valido.");
    }

    await admin.auth().revokeRefreshTokens(targetUid);

    // (opzionale) traccia su Firestore quando è avvenuta la revoca
    try {
      await db.collection("authRevocations").doc(targetUid).set({
        revokedAt: admin.firestore.FieldValue.serverTimestamp(),
      }, { merge: true });
    } catch (e) {
      // non bloccare la funzione per errori secondari
      logger.warn("Impossibile salvare il log di revoca:", e);
    }

    return { ok: true, uid: targetUid };
  }
);

exports.sendNewActivityNotification = onDocumentCreated(
  {
    document: "activities/{activityId}",
    region: "europe-west1", // o la tua regione
  },
  async (event) => {
    console.log("NUOVA ATTIVITà RILEVATA - INIZIO NOTIFICA");

    const snapshot = event.data;
    if (!snapshot) {
      console.error("Nessun dato nel documento");
      return;
    }

    const message = snapshot.data();
    const activityId = snapshot.id;

    // Evita di inviare notifiche per i messaggi già notificati
    if (message.notificationSent === true ) {
      console.log("Notifica già inviata per questo messaggio");
      return;
    }

    try {
      const recipientId = message.userId;
      const caregiverId = message.caregiverId || "caregiver";

      console.log(`Nuovo messaggio da ${caregiverId} a ${recipientId}`);

      // Recupera i dati del destinatario
      const userSnapshot = await admin.firestore()
        .collection("users")
        .where("email", "==", recipientId)
        .get();

      if (userSnapshot.empty) {
        console.error("Utente destinatario non trovato:", recipientId);
        return;
      }

      const userDoc = userSnapshot.docs[0];
      const userData = userDoc.data();
      const recipientToken = userData.token;

      console.log("Token FCM del destinatario:", recipientToken);

      if (!recipientToken) {
        console.error("Token FCM non trovato per:", recipientId);
        return;
      }

  
      // Prepara il payload della notifica
      const payload = {
        notification: {
          title: "Nuova Attività Assegnata",
          body: `"Ti è stata assegnata una nuova attività: "${message.title}".`,
        },
        data: {
          activityId: activityId,
          caregiverId: String(message.caregiverId || "utente"),
          type: "NEW_ACTIVITY",
          title: String(message.title || ""),
          description: String(message.description || "")
        },
        android: {
          priority: "high" // Priorità alta per Android
        },
        token: recipientToken,
      }

      // Invia la notifica
      const response = await admin.messaging().send(payload);
      console.log("Notifica inviata con successo:", response);

      await admin.firestore()
        .collection("activities")
        .doc(activityId)
        .update({
          notificationSent: true
        });
      
      return response;

    } catch (error) {
      console.error("Errore nell'invio della notifica:", error);
      return;
    }
  }
);

exports.sendActivityUpdatedNotification = onDocumentWritten(
  {
    document: "activities/{activityId}",
    region: "europe-west1",
  },
  async (event) => {
    console.log("ATTIVITÀ MODIFICATA - CONTROLLO NOTIFICA");

    const beforeData = event.data.before.data();
    const afterData = event.data.after.data();
    const activityId = event.params.activityId;

    // Evita notifiche per attività già notificate per questa modifica
    if (afterData.lastUpdateNotificationSent === true) {
      console.log("Notifica già inviata per questa modifica");
      return;
    }

    // Controlla se ci sono cambiamenti rilevanti
    const relevantChanges = checkRelevantActivityChanges(beforeData, afterData);
    if (!relevantChanges.hasChanges) {
      console.log("Nessun cambiamento rilevante per la notifica");
      return;
    }

    try {
      const recipientId = afterData.userId;
      const caregiverId = afterData.caregiverId || "caregiver";

      console.log(`Attività modificata da ${caregiverId} per ${recipientId}`);

      // Recupera i dati del destinatario (utente)
      const userSnapshot = await admin.firestore()
        .collection("users")
        .where("email", "==", recipientId)
        .get();

      if (userSnapshot.empty) {
        console.error("Utente destinatario non trovato:", recipientId);
        return;
      }

      const userDoc = userSnapshot.docs[0];
      const userData = userDoc.data();
      const recipientToken = userData.token;

      if (!recipientToken) {
        console.error("Token FCM non trovato per:", recipientId);
        return;
      }

      // Prepara il messaggio in base ai cambiamenti
      const notificationContent = generateActivityUpdateMessage(
        afterData.title, 
        relevantChanges
      );

      // Prepara il payload della notifica
      const payload = {
        notification: {
          title: "Attività Aggiornata",
          body: notificationContent,
        },
        data: {
          activityId: activityId,
          type: "ACTIVITY_UPDATED",
          title: "Attività Aggiornata",
          body: notificationContent,
          changes: JSON.stringify(relevantChanges)
        },
        android: {
          priority: "high"
        },
        token: recipientToken,
      };

      // Invia la notifica
      const response = await admin.messaging().send(payload);
      console.log("Notifica modifica attività inviata con successo:", response);

      // Marca come notificata
      await event.data.after.ref.update({
        lastUpdateNotificationSent: true,
      });

      return response;

    } catch (error) {
      console.error("Errore nell'invio della notifica modifica attività:", error);
      return;
    }
  }
);

exports.sendSubtaskUpdatedNotification = onDocumentWritten(
  {
    document: "subtasks/{subtaskId}",
    region: "europe-west1",
  },
  async (event) => {
    console.log("SOTTO-ATTIVITÀ MODIFICATA - CONTROLLO NOTIFICA");

    const beforeData = event.data.before.data();
    const afterData = event.data.after.data();
    const subtaskId = event.params.subtaskId;

    // Evita notifiche per modifiche già notificate
    if (afterData.lastUpdateNotificationSent === true) {
      console.log("Notifica già inviata per questa modifica della sotto-attività");
      return;
    }

    // Controlla se ci sono cambiamenti rilevanti
    const relevantChanges = checkRelevantSubtaskChanges(beforeData, afterData);
    if (!relevantChanges.hasChanges) {
      console.log("Nessun cambiamento rilevante nella sotto-attività");
      return;
    }

    try {
      // Recupera l'attività padre per ottenere l'userId
      const activitySnapshot = await admin.firestore()
        .collection("activities")
        .doc(afterData.activityId)
        .get();

      if (!activitySnapshot.exists) {
        console.error("Attività padre non trovata per subtask:", subtaskId);
        return;
      }

      const activityData = activitySnapshot.data();
      const recipientId = activityData.userId;
      const caregiverId = activityData.caregiverId || "caregiver";

      console.log(`Sotto-attività modificata da ${caregiverId} per ${recipientId}`);

      // Recupera i dati del destinatario (utente)
      const userSnapshot = await admin.firestore()
        .collection("users")
        .where("email", "==", recipientId)
        .get();

      if (userSnapshot.empty) {
        console.error("Utente destinatario non trovato:", recipientId);
        return;
      }

      const userDoc = userSnapshot.docs[0];
      const userData = userDoc.data();
      const recipientToken = userData.token;

      if (!recipientToken) {
        console.error("Token FCM non trovato per:", recipientId);
        return;
      }

      // Prepara il messaggio in base ai cambiamenti
      const notificationContent = generateSubtaskUpdateMessage(
        afterData.description, 
        relevantChanges
      );

      // Prepara il payload della notifica
      const payload = {
        notification: {
          title: "Sotto-attività Aggiornata",
          body: notificationContent,
        },
        data: {
          activityId: afterData.activityId,
          subtaskId: subtaskId,
          type: "SUBTASK_UPDATED",
          title: "Sotto-attività Aggiornata",
          body: notificationContent,
          changes: JSON.stringify(relevantChanges)
        },
        android: {
          priority: "high"
        },
        token: recipientToken,
      };

      // Invia la notifica
      const response = await admin.messaging().send(payload);
      console.log("Notifica modifica sotto-attività inviata con successo:", response);

      // Marca come notificata
      await event.data.after.ref.update({
        lastUpdateNotificationSent: true,
        lastUpdatedAt: admin.firestore.FieldValue.serverTimestamp()
      });

      return response;

    } catch (error) {
      console.error("Errore nell'invio della notifica modifica sotto-attività:", error);
      return;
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