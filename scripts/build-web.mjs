// Salin fail apps web ke folder www/ untuk dibungkus oleh Capacitor (apps Android).
import { cpSync, existsSync, mkdirSync, rmSync, copyFileSync } from "node:fs";
import { join } from "node:path";

const root = process.cwd();
const out = join(root, "www");

// Salin pustaka Capacitor (versi siap guna dalam pelayar) ke vendor/
const vendor = join(root, "vendor");
mkdirSync(vendor, { recursive: true });
const libs = [
  ["node_modules/@capacitor/core/dist/capacitor.js", "capacitor.js"],
  ["node_modules/@capacitor/local-notifications/dist/plugin.js", "capacitor-local-notifications.js"],
  ["node_modules/@capacitor/app/dist/plugin.js", "capacitor-app.js"]
];
for (const [src, name] of libs) {
  if (existsSync(join(root, src))) copyFileSync(join(root, src), join(vendor, name));
}

if (!existsSync(join(root, "sounds", "azan.mp3"))) {
  console.warn("AMARAN: sounds/azan.mp3 tiada. Apps web akan guna melodi azan ringkas terbina dalam.");
}

rmSync(out, { recursive: true, force: true });
mkdirSync(out, { recursive: true });
for (const item of ["index.html", "manifest.webmanifest", "sw.js", "icons", "sounds", "vendor"]) {
  const src = join(root, item);
  if (existsSync(src)) cpSync(src, join(out, item), { recursive: true });
}
console.log("Apps web disalin ke www/");
