// Builds the web version (site/) from the same page the Android app uses.
import fs from 'node:fs';
const A = 'app/src/main/assets/', head = `<link rel="manifest" href="manifest.webmanifest">
<link rel="apple-touch-icon" href="luach-180.png"><link rel="icon" href="luach-192.png">
<meta name="apple-mobile-web-app-capable" content="yes"><meta name="mobile-web-app-capable" content="yes">
<meta name="apple-mobile-web-app-title" content="Luach"><meta name="apple-mobile-web-app-status-bar-style" content="default">
<script>self.LUACH_WEB=1;if('serviceWorker' in navigator)navigator.serviceWorker.register('sw.js').catch(()=>{});navigator.storage?.persist?.()</script>
`;
const html = fs.readFileSync(A + 'index.html', 'utf8');
if (!html.includes('</head>')) throw new Error('No head');
fs.rmSync('site', { recursive: true, force: true });
fs.cpSync('web', 'site', { recursive: true });
fs.writeFileSync('site/index.html', html.replace('initial-scale=1"', 'initial-scale=1,viewport-fit=cover"').replace('</head>', () => head + '</head>'));
fs.writeFileSync('site/.nojekyll', '');
fs.copyFileSync(A + 'zips.js', 'site/zips.js');
