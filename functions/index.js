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
const { FieldValue } = require("firebase-admin/firestore");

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

exports.ActivityNotifications = onDocumentWritten(
  {
    document: "activities/{activityId}",
    region: "europe-west1",
  },
  async (event) => {
    console.log("🔔 UNIFIED ACTIVITY NOTIFICATION TRIGGERED");

    // Debug completo
    console.log("Before exists:", event.data.before.exists);
    console.log("After exists:", event.data.after.exists);
    console.log("Activity ID:", event.params.activityId);

    // CASO 1: NUOVA ATTIVITÀ CREATA
    if (!event.data.before.exists && event.data.after.exists) {
      console.log("📋 NUOVA ATTIVITÀ CREATA");
      const activityData = event.data.after.data();
      
      // Evita notifiche duplicate
      if (activityData.notificationSent !== true) {
        await sendNewActivityNotification(activityData, event.params.activityId);
      } else {
        console.log("Notifica già inviata per questa nuova attività");
      }
    }

    // CASO 2: ATTIVITÀ MODIFICATA
    else if (event.data.before.exists && event.data.after.exists) {
      console.log("🔄 ATTIVITÀ MODIFICATA");
      const beforeData = event.data.before.data();
      const afterData = event.data.after.data();
      
      // Evita notifiche duplicate
      if (afterData.lastUpdateNotificationSent !== true) {
        await sendActivityUpdateNotification(beforeData, afterData, event.params.activityId);
      } else {
        console.log("Notifica già inviata per questa modifica");
      }
    }

    // CASO 3: ATTIVITÀ ELIMINATA
    else if (event.data.before.exists && !event.data.after.exists) {
      console.log("🗑️ ATTIVITÀ ELIMINATA");
      const deletedActivityData = event.data.before.data();
      
      // Invia notifica di cancellazione
      await sendActivityDeletedNotification(deletedActivityData, event.params.activityId);
    }

    return null;
  }
);

// FUNZIONE PER NUOVE ATTIVITÀ
async function sendNewActivityNotification(activityData, activityId) {
  console.log("🎯 Invio notifica nuova attività...");
  
  try {
    const recipientId = activityData.userId;
    const caregiverId = activityData.caregiverId || "caregiver";

    console.log(`Nuova attività da ${caregiverId} per ${recipientId}`);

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
        body: `Ti è stata assegnata una nuova attività: "${activityData.title}".`,
      },
      data: {
        activityId: activityId,
        caregiverId: String(activityData.caregiverId || "utente"),
        type: "NEW_ACTIVITY",
        title: String(activityData.title || ""),
        description: String(activityData.description || "")
      },
      android: {
        priority: "high"
      },
      token: recipientToken,
    };

    // Invia la notifica
    const response = await admin.messaging().send(payload);
    console.log("✅ Notifica nuova attività inviata con successo:", response);

    // Marca come notificata
    await admin.firestore()
      .collection("activities")
      .doc(activityId)
      .update({
        notificationSent: true
      });

    return response;

  } catch (error) {
    console.error("❌ Errore nell'invio della notifica nuova attività:", error);
    return;
  }
}

// FUNZIONE PER ATTIVITÀ MODIFICATE
async function sendActivityUpdateNotification(beforeData, afterData, activityId) {
  console.log("🎯 Invio notifica attività modificata...");

  try {
    // Controlla se ci sono cambiamenti rilevanti
    const relevantChanges = checkRelevantActivityChanges(beforeData, afterData);
    console.log("Cambiamenti rilevanti:", JSON.stringify(relevantChanges));
    
    if (!relevantChanges.hasChanges) {
      console.log("Nessun cambiamento rilevante per la notifica");
      return;
    }

    const isCompletionEvent = relevantChanges.fields.some(
      change => change.field === 'isCompleted' && change.after === true
    );

    let recipientId;
    let notificationTitle;
    let notificationBody;
    let notificationType;

    if (isCompletionEvent) {
      console.log("✅ Attività completata: preparo notifica per Caregiver");
      recipientId = afterData.caregiverId;
      notificationTitle = "Attività Completata";
      notificationType = "ACTIVITY_COMPLETED";

      const userSenderSnapshot = await admin.firestore()
        .collection("users")
        .where("email", "==", afterData.userId)
        .get();

      let userName = "Utente";
      if (!userSenderSnapshot.empty) {
        const uData = userSenderSnapshot.docs[0].data();
        userName = `${uData.name || ""} ${uData.surname || ""}`.trim() || afterData.userId;
      }

      notificationBody = `L'attività "${afterData.title}" è stata completata da: ${userName}`;
    }
    else{
      console.log("✅ Attività modificata: preparo notifica per Utente");
      recipientId = afterData.userId;
      notificationTitle = "Attività Aggiornata";
      notificationType = "ACTIVITY_UPDATED";
      notificationBody = generateActivityUpdateMessage(afterData.title, relevantChanges);
    }

    console.log(`Invio a: ${recipientId} | Messaggio: ${notificationBody}`);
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
        title: notificationTitle,
        body: notificationBody,
      },
      data: {
        activityId: activityId,
        type: notificationType,
        title: notificationTitle,
        body: notificationBody,
        changes: JSON.stringify(relevantChanges)
      },
      android: {
        priority: "high"
      },
      token: recipientToken,
    };

    // Invia la notifica
    const response = await admin.messaging().send(payload);
    console.log("✅ Notifica modifica attività inviata con successo:", response);
    return response;

  } catch (error) {
    console.error("❌ Errore nell'invio della notifica modifica attività:", error);
    
    if (error.errorInfo) {
      console.error("Dettaglio errore FCM:", error.errorInfo);
    }
    return;
  }
}

// FUNZIONE UNIFICATA PER LE SOTTO-ATTIVITÀ (SOLO MODIFICHE)
exports.unifiedSubtaskNotifications = onDocumentWritten(
  {
    document: "subtasks/{subtaskId}",
    region: "europe-west1",
  },
  async (event) => {
    console.log("🔔 UNIFIED SUBTASK NOTIFICATION TRIGGERED");

    // Debug completo
    console.log("Before exists:", event.data.before.exists);
    console.log("After exists:", event.data.after.exists);
    console.log("Subtask ID:", event.params.subtaskId);

    // CASO 1: NUOVA SOTTO-ATTIVITÀ CREATA - NESSUNA NOTIFICA
    if (!event.data.before.exists && event.data.after.exists) {
      console.log("📋 NUOVA SOTTO-ATTIVITÀ CREATA - Nessuna notifica necessaria");
      return null;
    }

    // CASO 2: SOTTO-ATTIVITÀ MODIFICATA
    else if (event.data.before.exists && event.data.after.exists) {
      console.log("🔄 SOTTO-ATTIVITÀ MODIFICATA");
      const beforeData = event.data.before.data();
      const afterData = event.data.after.data();
      
      // Evita notifiche duplicate
      await sendSubtaskUpdateNotification(beforeData, afterData, event.params.subtaskId);  
    }

    // CASO 3: SOTTO-ATTIVITÀ ELIMINATA
    else if (event.data.before.exists && !event.data.after.exists) {
      console.log("🗑️ SOTTO-ATTIVITÀ ELIMINATA");
      const deletedSubtaskData = event.data.before.data();
      
      // Invia notifica di cancellazione
      await sendSubtaskDeletedNotification(deletedSubtaskData, event.params.subtaskId);
    }

    return null;
  }
);

// FUNZIONE PER SOTTO-ATTIVITÀ MODIFICATE
async function sendSubtaskUpdateNotification(beforeData, afterData, subtaskId) {
  console.log("🎯 Invio notifica sotto-attività modificata...");

  try {
    // Controlla se ci sono cambiamenti rilevanti
    const relevantChanges = checkRelevantSubtaskChanges(beforeData, afterData);
    console.log("Cambiamenti sotto-attività:", JSON.stringify(relevantChanges));
    
    if (!relevantChanges.hasChanges) {
      console.log("Nessun cambiamento rilevante nella sotto-attività");
      return;
    }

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
    let notificationTitle;
    let notificationType;
    const commentChange = relevantChanges.fields.find(f => f.field === 'userComment');
    let userSnapshot;
    if(commentChange){
      console.log(`Sotto-attività modificata da ${recipientId} per ${caregiverId} (commento aggiunto/modificato)`);
      userSnapshot = await admin.firestore()
      .collection("users")
      .where("email", "==", caregiverId)
      .get();

      if (userSnapshot.empty) {
        console.error("Utente destinatario non trovato:", caregiverId);
        return;
      }

      notificationTitle = "Nuovo commento dall'utente";
      notificationType = "SUBTASK_COMMENT";

    }else{
      const commentChangeCaregiver = relevantChanges.fields.find(f => f.field === 'caregiverComment');
      console.log(`Sotto-attività modificata da ${caregiverId} per ${recipientId}`);
      userSnapshot = await admin.firestore()
      .collection("users")
      .where("email", "==", recipientId)
      .get();

      if (userSnapshot.empty) {
        console.error("Utente destinatario non trovato:", recipientId);
        return;
      }
      if(commentChangeCaregiver){
        notificationTitle = "Nuovo commento dal caregiver";
        notificationType = "SUBTASK_CAREGIVER_COMMENT";
      }
      notificationTitle = "Sotto-attività Aggiornata";
      notificationType = "SUBTASK_UPDATED";
    }
    

    const userDoc = userSnapshot.docs[0];
    const userData = userDoc.data();
    const token = userData.token;

    if (!token) {
      console.error("Token FCM non trovato per:", userData.email);
      return;
    }

    // Prepara il messaggio in base ai cambiamenti
    const notificationContent = generateSubtaskUpdateMessage(
      afterData.description, 
      relevantChanges
    );

    console.log("Contenuto notifica:", notificationContent);

    // Prepara il payload della notifica
    const payload = {
      notification: {
        title: "Sotto-attività Aggiornata",
        body: notificationContent,
      },
      data: {
        activityId: afterData.activityId,
        subtaskId: subtaskId,
        type: notificationType,
        title: notificationTitle,
        body: notificationContent,
        changes: JSON.stringify(relevantChanges)
      },
      android: {
        priority: "high"
      },
      token: token,
    };

    // Invia la notifica
    const response = await admin.messaging().send(payload);
    console.log("✅ Notifica modifica sotto-attività inviata con successo:", response);
    return response;

  } catch (error) {
    console.error("❌ Errore nell'invio della notifica modifica sotto-attività:", error);
    return;
  }
}

// FUNZIONE PER ATTIVITÀ CANCELLATE
async function sendActivityDeletedNotification(deletedActivityData, activityId) {
  console.log("🎯 Invio notifica attività cancellata...");

  try {
    const recipientId = deletedActivityData.userId;
    const caregiverId = deletedActivityData.caregiverId || "caregiver";

    console.log(`Attività cancellata da ${caregiverId} per ${recipientId}`);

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

    console.log("Token FCM del destinatario:", recipientToken);

    if (!recipientToken) {
      console.error("Token FCM non trovato per:", recipientId);
      return;
    }

    // Prepara il payload della notifica
    const payload = {
      notification: {
        title: "Attività Eliminata",
        body: `L'attività "${deletedActivityData.title}" è stata eliminata.`,
      },
      data: {
        activityId: activityId,
        type: "ACTIVITY_DELETED",
        title: "Attività Eliminata",
        body: `L'attività "${deletedActivityData.title}" è stata eliminata.`
      },
      android: {
        priority: "high"
      },
      token: recipientToken,
    };

    // Invia la notifica
    const response = await admin.messaging().send(payload);
    console.log("✅ Notifica attività cancellata inviata con successo:", response);

    return response;

  } catch (error) {
    console.error("❌ Errore nell'invio della notifica attività cancellata:", error);
    return;
  }
}

// FUNZIONE PER SOTTO-ATTIVITÀ CANCELLATE
async function sendSubtaskDeletedNotification(deletedSubtaskData, subtaskId) {
  console.log("🎯 Invio notifica sotto-attività cancellata...");

  try {
    // Recupera l'attività padre per ottenere l'userId
    const activitySnapshot = await admin.firestore()
      .collection("activities")
      .doc(deletedSubtaskData.activityId)
      .get();

    if (!activitySnapshot.exists) {
      console.error("Attività padre non trovata per subtask cancellato:", subtaskId);
      return;
    }

    const activityData = activitySnapshot.data();
    const recipientId = activityData.userId;
    const caregiverId = activityData.caregiverId || "caregiver";

    console.log(`Sotto-attività cancellata da ${caregiverId} per ${recipientId}`);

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

    // Prepara il payload della notifica
    const payload = {
      notification: {
        title: "Sotto-attività Eliminata",
        body: `La sotto-attività "${deletedSubtaskData.description}" è stata eliminata.`,
      },
      data: {
        activityId: deletedSubtaskData.activityId,
        subtaskId: subtaskId,
        type: "SUBTASK_DELETED",
        title: "Sotto-attività Eliminata",
        body: `La sotto-attività "${deletedSubtaskData.description}" è stata eliminata.`
      },
      android: {
        priority: "high"
      },
      token: recipientToken,
    };

    // Invia la notifica
    const response = await admin.messaging().send(payload);
    console.log("✅ Notifica sotto-attività cancellata inviata con successo:", response);

    return response;

  } catch (error) {
    console.error("❌ Errore nell'invio della notifica sotto-attività cancellata:", error);
    return;
  }
}

//FUNZIONE PER CONTROLLO SCADENZE ATTIVITÀ
exports.checkActivityDeadlines = onSchedule(
    {
      schedule: "0 0 * * *", 
      timeZone: "Europe/Rome",
    },
    async () => {
      console.log("=== INIZIO CONTROLLO SCADENZE ===");
      
      try {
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

              await db.collection("notifications").add({
                userId: activity.caregiverId || "utente",
                utente: nome + " " + cognome,
                type: "activity_overdue",
                activityId: doc.id,
                activityName: activity.title,
                scheduledDate: scheduledDate,
                read: false,
                timestamp: new Date(),
              });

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

//FUNZIONE PER NOTIFICHE CHAT
exports.sendChatNotification = onDocumentCreated(
  {
    document: "chats/{chatId}/messages/{messageId}",
    region: "europe-west1",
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

    if (message.notificationSent === true) {
      console.log("Notifica già inviata per questo messaggio");
      return;
    }

    try {
      const userIds = chatId.split('_');
      const recipientId = userIds[0] === message.senderId ? userIds[1] : userIds[0];

      console.log(`Nuovo messaggio da ${message.senderId} a ${recipientId}`);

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
          title: senderName,
          body: message.text
        },
        android: {
          priority: "high"
        },
        token: recipientToken,
      }

      const response = await admin.messaging().send(payload);
      console.log("Notifica inviata con successo:", response);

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

//FUNZIONE PER REVOCA TOKEN DI ACCESSO
exports.revokeTokens = onCall(
  { region: "europe-west1" },
  async (request) => {
    if (!request.auth) {
      throw new HttpsError("unauthenticated", "Login richiesto.");
    }

    const callerUid = request.auth.uid;
    const targetUid = request.data?.uid;

    if (!targetUid || targetUid !== callerUid) {
      throw new HttpsError("permission-denied", "UID non valido.");
    }

    await admin.auth().revokeRefreshTokens(targetUid);

    try {
      await db.collection("authRevocations").doc(targetUid).set({
        revokedAt: admin.firestore.FieldValue.serverTimestamp(),
      }, { merge: true });
    } catch (e) {
      logger.warn("Impossibile salvare il log di revoca:", e);
    }

    return { ok: true, uid: targetUid };
  }
);

//FUNZIONE PER CONTEGGIO GIORNI COMPLETATI
exports.updateDailyStreaks = onSchedule(
  {
    schedule: "59 23 * * *", // Esegue ogni giorno alle 23:59
    timeZone: "Europe/Rome",
  },
  async () => {
    console.log("=== CALCOLO COMPLETAMENTO GIORNALIERO ===");
    
    try {
      const now = new Date();
      const todayStr = formatDate(now); 
      
      console.log(`Analisi attività per la data: ${todayStr}`);

      // TUTTE le attività previste per oggi
      const activitiesSnapshot = await db.collection("activities")
        .where("scheduledDate", "==", todayStr)
        .get();

      if (activitiesSnapshot.empty) {
        console.log("Nessuna attività programmata per oggi.");
        return;
      }

      // Struttura: { userId: { total: 0, completed: 0 } }
      const userStats = {};

      activitiesSnapshot.docs.forEach(doc => {
        const data = doc.data();
        const userId = data.userId;

        if (!userId) return;

        if (!userStats[userId]) {
          userStats[userId] = { total: 0, completed: 0 };
        }

        userStats[userId].total += 1;
        
        // Controlla se è completata
        if (data.isCompleted === true) {
          userStats[userId].completed += 1;
        }
      });

      // Aggiorna gli utenti che hanno completato tutto
      const batch = db.batch();
      let count = 0;
      for (const [userId, stats] of Object.entries(userStats)) {
        if (stats.total > 0 && stats.total === stats.completed) {
          console.log(`Utente ${userId}: COMPLETATO (${stats.completed}/${stats.total}) -> Incremento day_count`);
          
          const userSnapshot = await db.collection("users")
            .where("email", "==", userId)
            .limit(1)
            .get();

          if (!userSnapshot.empty) {
            const userDocRef = userSnapshot.docs[0].ref;
            batch.update(userDocRef, {
              day_count: FieldValue.increment(1),
            });
            count ++;
          }
        } else {
          console.log(`Utente ${userId}: NON COMPLETATO (${stats.completed}/${stats.total})`);
        }
      }

      if(count > 0){
        await batch.commit();
        console.log(`✅ Aggiornati ${count} utenti con day_count incrementato.`);
      }

    } catch (error) {
      console.error("❌ Errore nel calcolo streak giornaliero:", error);
    }
  }
);

// FUNZIONI HELPER
function checkRelevantActivityChanges(beforeData, afterData) {
  const changes = {
    hasChanges: false,
    fields: []
  };

  const relevantFields = ['title','isCompleted','caregiverActivityComment','caregiverRating'];

  relevantFields.forEach(field => {
    if (beforeData[field] !== afterData[field]) {
      changes.fields.push({
        field: field,
        before: beforeData[field],
        after: afterData[field]
      });
      changes.hasChanges = true;
    }
  });

  return changes;
}

function generateActivityUpdateMessage(activityTitle, changes) {
  
  const titleChange = changes.fields.find(change => change.field === 'title');
  if (titleChange) {
    return `L'attività è stata rinominata da "${titleChange.before}" a "${titleChange.after}"`;
  }

  const CaregiverCommentChange = changes.fields.find(change => change.field === 'caregiverActivityComment');
  const CaregiverRatingChange = changes.fields.find(change => change.field === 'caregiverRating');
  if (CaregiverCommentChange && CaregiverRatingChange) {
    return `L'attività ha un nuovo commento dal caregiver: "${CaregiverCommentChange.after}" e una nuova valutazione: "${CaregiverRatingChange.after}"`;
  }

  if (changes.fields.length === 0) {
    return `L'attività "${activityTitle}" è stata aggiornata`;
  }

  const fieldMessages = {
    'title': 'titolo',
    'description': 'descrizione', 
    'isCompleted': 'stato completamento'
  };

  const changedFields = changes.fields.map(change => 
    fieldMessages[change.field] || change.field
  ).join(', ');

  return `L'attività "${activityTitle}" ha aggiornato: ${changedFields}`;
}

function checkRelevantSubtaskChanges(beforeData, afterData) {
  console.log("🔍 DEBUG CHECK CHANGES:");
  console.log(`Before userComment: '${beforeData.userComment}' (Type: ${typeof beforeData.userComment})`);
  console.log(`After userComment:  '${afterData.userComment}' (Type: ${typeof afterData.userComment})`);

  const changes = {
    hasChanges: false,
    fields: []
  };

  const relevantFields = ['description','userComment','caregiverComment'];

  relevantFields.forEach(field => {
    if (beforeData[field] !== afterData[field]) {
      changes.fields.push({
        field: field,
        before: beforeData[field],
        after: afterData[field]
      });
      changes.hasChanges = true;
    }
  });

  return changes;
}

  function generateSubtaskUpdateMessage(subtaskDescription, changes) {
  const baseMessage = `La sotto-attività "${subtaskDescription}"`;
  
  
  const descriptionChange = changes.fields.find(change => change.field === 'description');
  const hasCommentChange = changes.fields.some(f => f.field === 'userComment');
  const hasCaregiverCommentChange = changes.fields.some(f => f.field === 'caregiverComment');

  if (hasCommentChange) {
    const commentChange = changes.fields.find(f => f.field === 'userComment');
    return `${baseMessage} ha un nuovo commento: "${commentChange.after}"`;
  }

  if(hasCaregiverCommentChange){
    const caregiverCommentChange = changes.fields.find(f => f.field === 'caregiverComment');
    return `${baseMessage} ha un nuovo commento dal caregiver: "${caregiverCommentChange.after}"`;
  }

  if (descriptionChange) {
    return `La sotto-attività è stata rinominata da "${descriptionChange.before}" a "${descriptionChange.after}"`;
  }


  return `${baseMessage} è stata aggiornata`;
}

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