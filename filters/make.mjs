import fs from "fs"; import { build } from "./f.mjs";
const n=["easylist","easyprivacy","ubo","ubo26","quick","mobile","uboprivacy","unbreak","arabic","turkish","agmobile"];
const e=build(n.map(x=>fs.readFileSync(x+".txt","utf8"))); const b=e.serialize(); fs.writeFileSync(process.argv[2]+"/engine.bin",b); fs.writeFileSync(process.argv[2]+"/engine.json",String(Date.now())); console.log("engine",b.length);
