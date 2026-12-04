// Storage rules tests: avatars and child screenshots. The rules look up the
// child's linkedParents in Firestore, so this needs both the Firestore and the
// Storage emulators (and the same project id for both).
import { readFileSync } from "node:fs";
import { after, before, beforeEach, describe, it } from "node:test";
import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} from "@firebase/rules-unit-testing";
import { doc, setDoc } from "firebase/firestore";

const CHILD = "child1";
const LONELY = "child2"; // a child phone nobody has linked yet
const PARENT = "parent1";
const STRANGER = "stranger";

const JPEG = { contentType: "image/jpeg" };
const bytes = (n = 16) => new Uint8Array(n);

let env;
const storageAs = (uid) => env.authenticatedContext(uid).storage();
const anon = () => env.unauthenticatedContext().storage();
const put = (storage, path, data = bytes(), meta = JPEG) => storage.ref(path).put(data, meta);
const read = (storage, path) => storage.ref(path).getMetadata();
const remove = (storage, path) => storage.ref(path).delete();

before(async () => {
  const rules = (name) => readFileSync(new URL(`../${name}`, import.meta.url), "utf8");
  env = await initializeTestEnvironment({
    projectId: process.env.GCLOUD_PROJECT || "demo-watchdog",
    firestore: { rules: rules("firestore.rules") },
    storage: { rules: rules("storage.rules") },
  });
});
after(() => env.cleanup());

beforeEach(async () => {
  await env.clearFirestore();
  await env.clearStorage();
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, `children/${CHILD}`), { role: "CHILD", linkedParents: [PARENT] });
    await setDoc(doc(db, `children/${LONELY}`), { role: "CHILD", linkedParents: [] });
    const storage = ctx.storage();
    await put(storage, `avatars/${CHILD}.jpg`);
    await put(storage, `avatars/${PARENT}.jpg`);
    await put(storage, `screenshots/${CHILD}/1000.jpg`);
  });
});

describe("avatars", () => {
  it("a user uploads their own avatar", async () => {
    await assertSucceeds(put(storageAs(PARENT), `avatars/${PARENT}.jpg`));
    await assertSucceeds(put(storageAs(CHILD), `avatars/${CHILD}.jpg`));
  });
  it("nobody uploads someone else's avatar, a non-image or a huge file", async () => {
    await assertFails(put(storageAs(STRANGER), `avatars/${CHILD}.jpg`));
    await assertFails(put(storageAs(PARENT), `avatars/${CHILD}.jpg`));
    await assertFails(put(storageAs(PARENT), `avatars/${PARENT}.png`));
    await assertFails(put(storageAs(PARENT), `avatars/${PARENT}.jpg`, bytes(), { contentType: "text/html" }));
    await assertFails(put(storageAs(PARENT), `avatars/${PARENT}.jpg`, bytes(5 * 1024 * 1024)));
    await assertFails(put(anon(), `avatars/${PARENT}.jpg`));
  });
  it("owner and linked parents read a child's avatar; strangers don't", async () => {
    await assertSucceeds(read(storageAs(CHILD), `avatars/${CHILD}.jpg`));
    await assertSucceeds(read(storageAs(PARENT), `avatars/${CHILD}.jpg`));
    await assertSucceeds(read(storageAs(PARENT), `avatars/${PARENT}.jpg`));
    await assertFails(read(storageAs(STRANGER), `avatars/${CHILD}.jpg`));
    await assertFails(read(storageAs(STRANGER), `avatars/${PARENT}.jpg`));
    await assertFails(read(storageAs(CHILD), `avatars/${PARENT}.jpg`));
    await assertFails(read(anon(), `avatars/${CHILD}.jpg`));
  });
});

describe("screenshots", () => {
  it("a supervised child uploads a plain <millis>.jpg|png screenshot", async () => {
    await assertSucceeds(put(storageAs(CHILD), `screenshots/${CHILD}/1700000000000.jpg`));
    await assertSucceeds(put(storageAs(CHILD), `screenshots/${CHILD}/1700000000001.png`, bytes(), { contentType: "image/png" }));
  });
  it("uploads are refused for other folders, odd names, non-images and big files", async () => {
    await assertFails(put(storageAs(STRANGER), `screenshots/${CHILD}/2000.jpg`));
    await assertFails(put(storageAs(PARENT), `screenshots/${CHILD}/2000.jpg`));
    await assertFails(put(storageAs(CHILD), `screenshots/${CHILD}/1234567890123456.jpg`));
    await assertFails(put(storageAs(CHILD), `screenshots/${CHILD}/shot.jpg`));
    await assertFails(put(storageAs(CHILD), `screenshots/${CHILD}/2000.gif`));
    await assertFails(put(storageAs(CHILD), `screenshots/${CHILD}/2000.jpg`, bytes(), { contentType: "application/pdf" }));
    await assertFails(put(storageAs(CHILD), `screenshots/${CHILD}/2000.jpg`, bytes(10 * 1024 * 1024)));
    await assertFails(put(anon(), `screenshots/${CHILD}/2000.jpg`));
  });
  it("an unlinked child can't use the bucket as free storage", async () => {
    await assertFails(put(storageAs(LONELY), `screenshots/${LONELY}/2000.jpg`));
    await assertFails(put(storageAs(STRANGER), `screenshots/${STRANGER}/2000.jpg`));
  });
  it("the child and its linked parents read and delete; strangers can't", async () => {
    await assertFails(read(storageAs(STRANGER), `screenshots/${CHILD}/1000.jpg`));
    await assertFails(remove(storageAs(STRANGER), `screenshots/${CHILD}/1000.jpg`));
    await assertFails(read(anon(), `screenshots/${CHILD}/1000.jpg`));
    await assertSucceeds(read(storageAs(CHILD), `screenshots/${CHILD}/1000.jpg`));
    await assertSucceeds(read(storageAs(PARENT), `screenshots/${CHILD}/1000.jpg`));
    await assertSucceeds(remove(storageAs(PARENT), `screenshots/${CHILD}/1000.jpg`));
  });
  it("the child deletes its own screenshot", async () => {
    await assertSucceeds(remove(storageAs(CHILD), `screenshots/${CHILD}/1000.jpg`));
  });
});
