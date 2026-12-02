const { onDocumentCreated, onDocumentUpdated } = require("firebase-functions/v2/firestore");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");

initializeApp();

const db = getFirestore();

async function getReceiverToken(uid) {
  if (!uid) return null;
  const snap = await db.collection("users").doc(uid).get();
  if (!snap.exists) return null;
  const token = snap.get("fcmToken");
  return typeof token === "string" && token.length > 0 ? token : null;
}

exports.sendIncomingCallNotification = onDocumentCreated("calls/{callId}", async (event) => {
  const data = event.data?.data();
  if (!data || data.status !== "CALLING") return;

  const token = await getReceiverToken(data.receiverUid);
  if (!token) return;

  await getMessaging().send({
    token,
    android: {
      priority: "high",
      ttl: 30000,
    },
    data: {
      type: "call",
      callId: String(data.callId || event.params.callId),
      callerUid: String(data.callerUid || ""),
      callerName: String(data.callerName || "PingRoom Caller"),
      callerPhotoUrl: String(data.callerPhotoUrl || ""),
      callType: String(data.type || "VIDEO"),
    },
  });
});

exports.sendCallStatusNotification = onDocumentUpdated("calls/{callId}", async (event) => {
  const before = event.data?.before?.data();
  const after = event.data?.after?.data();
  if (!after || !before || before.status === after.status) return;

  if (!["ENDED", "DECLINED", "MISSED"].includes(after.status)) return;

  const token = await getReceiverToken(after.receiverUid);
  if (!token) return;

  const pushType = after.status === "MISSED" ? "call_missed" : "call_ended";
  await getMessaging().send({
    token,
    android: {
      priority: "high",
      ttl: 30000,
    },
    data: {
      type: pushType,
      callId: String(after.callId || event.params.callId),
      callerUid: String(after.callerUid || ""),
      callerName: String(after.callerName || "PingRoom Caller"),
      callType: String(after.type || "VIDEO"),
    },
  });
});
