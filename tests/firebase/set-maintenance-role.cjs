const { applicationDefault, initializeApp, deleteApp } = require('firebase-admin/app');
const { getAuth } = require('firebase-admin/auth');

async function main() {
  const [projectId, email, action] = process.argv.slice(2);
  if (!projectId || !email || !['grant', 'revoke'].includes(action)) {
    throw new Error('Usage: node tests/firebase/set-maintenance-role.cjs PROJECT_ID ACCOUNT_EMAIL grant|revoke');
  }
  const app = initializeApp({ credential: applicationDefault(), projectId });
  try {
    const auth = getAuth(app);
    const user = await auth.getUserByEmail(email);
    const claims = { ...user.customClaims };
    if (action === 'grant') claims.admin = true;
    else delete claims.admin;
    await auth.setCustomUserClaims(user.uid, claims);
    console.log(`Maintenance role ${action} completed in ${projectId}. Sign out and sign in again to refresh the claim.`);
  } finally {
    await deleteApp(app);
  }
}

main().catch(error => {
  console.error(error.message);
  process.exitCode = 1;
});
