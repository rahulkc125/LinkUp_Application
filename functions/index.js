const functions = require("firebase-functions");
const admin = require("firebase-admin");
admin.initializeApp();

const firestore = admin.firestore();
// The unused 'database' variable has been removed.

// This comment has been shortened to fit within the line limit.
// Watches for status changes in the Realtime Database.
exports.onUserStatusChanged = functions.database.ref("/status/{uid}")
    .onWrite(async (change, context) => {
      // Get the data from the event.
      const eventStatus = change.after.val();

      // Get the uid of the user.
      const uid = context.params.uid;

      // Create a reference to the user's document in Firestore.
      const userFirestoreRef = firestore.doc(`users/${uid}`);

      // If the user's status has been updated.
      // We check the 'before' data to ensure we don't trigger on creation.
      if (change.before.exists() &&
          eventStatus.last_changed > change.before.val().last_changed) {
        // If the user went offline, update Firestore.
        if (eventStatus.state === "offline") {
          await userFirestoreRef.update({
            availability: 0,
          });
        }
        // If the user came online, update Firestore.
        if (eventStatus.state === "online") {
          await userFirestoreRef.update({
            availability: 1,
          });
        }
      }
    });

// A newline has been added at the end of the file.