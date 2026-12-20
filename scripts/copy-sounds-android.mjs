// Salin bunyi azan & bunyi biasa ke res/raw supaya Android boleh mainkannya
// sebagai bunyi notifikasi walaupun skrin dikunci atau apps ditutup.
import { copyFileSync, existsSync, mkdirSync } from "node:fs";
import { join } from "node:path";

const root = process.cwd();
const raw = join(root, "android", "app", "src", "main", "res", "raw");
mkdirSync(raw, { recursive: true });

const sounds = ["azan.mp3", "azan_subuh.mp3", "notifikasi.mp3"];
let missing = false;
for (const name of sounds) {
  const src = join(root, "sounds", name);
  if (!existsSync(src)) {
    console.error(`RALAT: sounds/${name} tiada. Letakkan fail bunyi itu dalam folder sounds/ dahulu.`);
    missing = true;
    continue;
  }
  copyFileSync(src, join(raw, name));
  console.log(`Disalin: sounds/${name} -> res/raw/${name}`);
}
if (missing) process.exit(1);
