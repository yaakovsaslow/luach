// Writes the zip code table used by the app. Data: GeoNames (CC BY 4.0), from the zipcodes-us package.
import fs from 'node:fs';
import vm from 'node:vm';
import * as m from 'zipcodes-us';
const find = m.find || m.default?.find || m.default?.default?.find;
const html = fs.readFileSync('app/src/main/assets/index.html', 'utf8');
const zipTz = vm.runInNewContext(html.match(/<script id="core">([\s\S]*?)<\/script>/)[1] + ';zipTz');
const clean = s => String(s || '').replace(/[|`\\$\n]/g, ' ').trim();
const rows = [], none = {};
for (let i = 1; i < 1e5; i++) {
  const z = String(i).padStart(5, '0'), a = find.call(m.default, z);
  if (!a?.isValid || !(a.latitude || a.longitude)) continue;
  if (!zipTz(z, a.stateCode, a.county)) { none[a.stateCode] = (none[a.stateCode] || 0) + 1; continue; }
  rows.push([z, clean(a.city), a.stateCode, clean(a.county), a.latitude, a.longitude].join('|'));
}
fs.writeFileSync('app/src/main/assets/zips.js', 'self.LUACH_ZIPS=`' + rows.join('\n') + '`;');
console.log(rows.length, 'zip codes; no time zone:', none);
const want = { 11219: 'New_York', 10952: 'New_York', '08701': 'New_York', 21215: 'New_York', 33154: 'New_York', 60645: 'Chicago', 77096: 'Chicago', 80204: 'Denver', 85016: 'Phoenix', 90035: 'Los_Angeles', 37203: 'Chicago', 37405: 'New_York', 32501: 'Chicago', 46320: 'Chicago', 42101: 'Chicago', 79912: 'Denver', 83814: 'Los_Angeles', 57701: 'Denver', 69361: 'Denver' };
for (const z in want) {
  const r = rows.find(x => x.startsWith(z)), f = r?.split('|'), tz = f && zipTz(z, f[2], f[3]);
  console.log(r, tz);
  if (!tz?.endsWith(want[z])) throw new Error('Wrong time zone for ' + z);
}
if (rows.length < 30000) throw new Error('Zip code table is too short');
