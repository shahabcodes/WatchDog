# Handing the keys to the supervisor

Shield only protects the person using the phone if that person cannot change
Shield by himself. Today he can: he owns the code, the signing key, the server
and the phone. This page moves three things to the supervisor (called **she**
below; **he** is the person Shield supervises):

1. the GitHub repository, and with it the key that signs Shield;
2. the approval and the waiting period for every release;
3. the Firebase project (the server).

Do these steps together, in one sitting, on her accounts. About 45 minutes.
She needs no coding knowledge afterwards: her whole job is to read one line and
press Approve or Reject.

Menu names below are GitHub's and Firebase's at the time of writing; they move
things around, so look for the nearest name if one is missing.

## What she will see after this

- **A GitHub email for every release**, asking her to approve it. The page
  starts with one of two lines:
  - "✅ This update does not change how restrictions work", or
  - "⚠️ This update CHANGES how restrictions are applied or removed", with the
    list of files that changed.
- **A Watch Dog alert when the phone actually updates**, saying the same thing,
  and a different alert if Shield goes back to an older version or is signed
  with a different key.
- **The alerts Watch Dog already sends**: protection switched off, USB debugging
  on, no contact for 3 hours.

Her rule of thumb: a ✅ update can be approved. For a ⚠️ update, ask him what
changed and why, and when unsure, wait or reject. A rejected release costs
nothing; it can be built again later.

## Part 1 — Move the repository to her GitHub account

1. She creates a GitHub account (if she has none) and turns on two-factor
   sign-in. He must not know its password or hold its second factor.
2. He opens the repository → **Settings → General → Danger Zone → Transfer
   ownership**, and transfers it to her account. She accepts by email.
3. She opens the repository → **Settings → Collaborators** and adds him. On a
   personal account a collaborator can push code but cannot open Settings,
   secrets or environments. That is the point.
4. She checks **Settings → Secrets and variables → Actions**. The secrets
   `RELEASE_KEYSTORE_B64`, `RELEASE_KEYSTORE_PASSWORD` and `MAPS_API_KEY`
   should have moved with the repository. Nobody can read a secret back, only
   replace it. If they are missing, see "If the signing key is lost" below.

## Part 2 — Approval and a waiting period for every release

Releases are signed by a separate build job that runs in an environment called
`release` (`.github/workflows/android.yml`). The first release after this
change creates that environment with no protection. She then locks it:

1. **Settings → Environments → release.**
2. **Required reviewers**: tick it and add herself. Tick **Prevent
   self-review**.
3. **Wait timer**: 4320 minutes (72 hours). The longest GitHub allows is 30
   days.
4. Untick **Allow administrators to bypass configured protection rules**.
5. **Deployment branches and tags**: choose **Selected branches and tags** and
   add `main` only.
6. Move the signing key into the environment so no other build can touch it.
   Under **Environment secrets** she cannot copy the old values (they are
   unreadable), so this needs the key file once:
   - if he still has the release keystore file and its password, she adds them
     as environment secrets `RELEASE_KEYSTORE_B64` (the file, base64) and
     `RELEASE_KEYSTORE_PASSWORD`, then deletes the two repository-level
     secrets of the same names, and he deletes every copy he has while she
     watches (files, backups, password manager, cloud drive);
   - if he has no copy, leave the repository-level secrets where they are.
     Only she can change them now, and with steps 2–5 a build still cannot
     publish without her. The remaining gap is described under "What this does
     not stop".

From now on a release goes: he pushes to `main` → the build runs its tests →
she gets an email → she approves → 72 hours pass → the apps are signed and
published. Builds from any other branch are never signed with the release key,
so they cannot be installed over the real Shield.

## Part 3 — Move the server (Firebase) to her Google account

1. She signs in to the Firebase console with her own Google account.
2. He opens the project → **Project settings → Users and permissions** and adds
   her as **Owner**. She accepts.
3. She changes his role from Owner to **Viewer**, or removes him. With Viewer
   he can read logs but cannot change rules, data or functions. If he needs to
   deploy server changes, she can raise him to Editor for that day and lower it
   again; an Editor can delete restrictions and change the rules, so it should
   not be left on.
4. If the project has a billing account in his name, she either becomes its
   administrator too or accepts that he could close billing (which stops the
   alerts; Watch Dog then shows "no contact").
5. Any saved logins on his computer stop working once his role is lowered:
   `firebase login` tokens and service-account key files. She opens **Project
   settings → Service accounts → Manage service account permissions** and
   deletes any keys listed there.

## Part 4 — On the phone

1. Install the first release that contains this change on his phone and on her
   Watch Dog. From then on Shield reports its version and signing key.
2. In Watch Dog → Protection, keep **Uninstall protection** on and set a
   protection PIN only she knows.
3. In Watch Dog → Protection → Alerts, keep **Protection turned off** and
   **Not checking in** on. The update alerts use the first switch.

## What this does not stop

Be honest with each other about these. They are not hidden by anything in the
app; they are only made visible.

- **A factory reset or a second phone.** Watch Dog reports "no contact" after 3
  hours. Nothing more is possible from an app.
- **A copy of the old signing key.** If he kept one, he can sign his own Shield.
  Watch Dog cannot tell, because the key is the same. The cure is the key
  rotation below, done with a password only she types.
- **A hidden change in a ⚠️ release.** The check lists which files changed, not
  what the change does. The 72-hour wait is the real protection: she can ask,
  and he has three days to change his mind.
- **Changing the check itself.** The check, the build workflow and the signing
  files are on the watched list, so that shows up as a ⚠️ release.
- **Asking an AI assistant for a "test build".** The assistant used on this
  project has a standing instruction to refuse any build that weakens
  restrictions without her approval. Other tools have no such rule, which is
  why the key matters more than the promise.

## If the signing key is lost, or he may still have a copy

Android lets an app move to a new key if the old key vouches for it (a
"lineage"); this project already did that once (`keystore/signing-lineage.bin`).
Doing it again needs the old key one last time:

1. She creates a new keystore on her own computer with a password only she
   knows (`keytool -genkeypair -keystore new.p12 -storetype PKCS12 -alias
   watchdog -keyalg RSA -keysize 4096 -validity 10000`).
2. With the old keystore present, extend the lineage: `apksigner rotate --in
   keystore/signing-lineage.bin --out keystore/signing-lineage.bin
   --old-signer --ks old.p12 --ks-key-alias watchdog --new-signer --ks new.p12
   --ks-key-alias watchdog`.
3. Commit the new lineage file, put the new keystore and password into the
   `release` environment secrets, and change the signing step in the workflow
   to sign with the new key last.
4. Destroy the old keystore.

This rotation has not been tried on this project. Test it on a spare phone
before relying on it. If the old key is gone entirely and nobody has a copy,
the only way to a new key is to uninstall Shield and install a fresh one, which
she should do herself.
