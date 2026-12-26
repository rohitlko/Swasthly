'use strict';

// The same places as in the app's AccountData.kt. A test compares them.
const COLLECTIONS = [
  'water', 'habits', 'foodLog', 'dishes', 'savedMeals', 'products', 'workouts', 'gymDays', 'weights', 'exercises',
];
const SETTINGS = ['calories', 'gym', 'water', 'consent'];
const BATCH_SIZE = 300;

const byId = (id) => document.getElementById(id);
const auth = firebase.auth();
const db = firebase.firestore();

const MESSAGES = {
  'auth/invalid-credential': "That email or password isn't right.",
  'auth/wrong-password': "That email or password isn't right.",
  'auth/user-not-found': "That email or password isn't right.",
  'auth/invalid-email': 'Please enter a valid email address.',
  'auth/too-many-requests': 'Too many attempts. Please wait a few minutes and try again.',
  'auth/network-request-failed': 'No internet connection. Please try again.',
  'auth/popup-blocked': 'Your browser blocked the Google window. Please allow it and try again.',
};

function say(text) {
  byId('message').textContent = text;
}

/** Shows one step, or none while something is running. */
function show(step) {
  byId('login').hidden = step !== 'login';
  byId('confirm').hidden = step !== 'confirm';
}

async function run(text, action, stepIfItFails) {
  show(null);
  say(text);
  try {
    await action();
  } catch (error) {
    console.error(error.code || error);
    const isCancelled = ['auth/popup-closed-by-user', 'auth/cancelled-popup-request'].includes(error.code);
    say(isCancelled ? '' : MESSAGES[error.code] || 'Something went wrong. Please try again.');
    show(stepIfItFails);
  }
}

function askToConfirm(user) {
  say('');
  byId('password').value = '';
  byId('who').textContent = user.email;
  byId('understand').checked = false;
  show('confirm');
}

async function deleteCollection(collection) {
  for (;;) {
    const found = await collection.limit(BATCH_SIZE).get({ source: 'server' });
    if (found.empty) return;
    const batch = db.batch();
    found.docs.forEach((document) => batch.delete(document.ref));
    await batch.commit();
  }
}

/** The login goes last: without it, nobody could delete what's left. */
async function deleteEverything(user) {
  // Without a verified email, nothing could be saved, and the database refuses to look.
  if (user.emailVerified) {
    const home = db.collection('users').doc(user.uid);
    for (const name of COLLECTIONS) await deleteCollection(home.collection(name));
    const batch = db.batch();
    SETTINGS.forEach((name) => batch.delete(home.collection('settings').doc(name)));
    batch.delete(home);
    await batch.commit();
  }
  await user.delete();
}

byId('login').addEventListener('submit', (event) => {
  event.preventDefault();
  run('Logging in…', async () => {
    const result = await auth.signInWithEmailAndPassword(byId('email').value.trim(), byId('password').value);
    askToConfirm(result.user);
  }, 'login');
});

byId('google').addEventListener('click', () => run('Waiting for Google…', async () => {
  const result = await auth.signInWithPopup(new firebase.auth.GoogleAuthProvider());
  if (result.additionalUserInfo && result.additionalUserInfo.isNewUser) {
    // This Google account never used Swasthly, so the login that was just made goes away again.
    await result.user.delete();
    say('There is no Swasthly account for this Google account.');
    show('login');
    return;
  }
  askToConfirm(result.user);
}, 'login'));

byId('forgot').addEventListener('click', () => {
  const email = byId('email');
  if (!email.reportValidity()) return;
  run('Sending…', async () => {
    await auth.sendPasswordResetEmail(email.value.trim());
    say('If there is an account for this email, a link to set a new password is on its way.');
    show('login');
  }, 'login');
});

byId('confirm').addEventListener('submit', (event) => {
  event.preventDefault();
  run('Deleting your data… Please keep this page open.', async () => {
    await deleteEverything(auth.currentUser);
    say('Your account and all your data are deleted. Take care!');
  }, 'confirm');
});

byId('cancel').addEventListener('click', () => run('', async () => {
  await auth.signOut();
  show('login');
}, 'login'));

// Never stays logged in: someone else may use this computer.
auth.setPersistence(firebase.auth.Auth.Persistence.NONE).then(() => show('login'));
