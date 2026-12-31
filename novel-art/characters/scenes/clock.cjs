// Overlay the time of arrival without changing the two recorded games.
const sharp = require('sharp')
const dial = Buffer.from(`<svg xmlns="http://www.w3.org/2000/svg" width="68" height="68">
<radialGradient id="paper"><stop stop-color="#efdad1"/><stop offset="1" stop-color="#e3ccc2"/></radialGradient>
<circle cx="34" cy="34" r="30" fill="url(#paper)"/>
<path d="M34 7V34L16 44.4" stroke="#180f14" stroke-width="3" fill="none" stroke-linecap="round"/>
<circle cx="34" cy="34" r="3.5" fill="#180f14"/></svg>`)
sharp('291-cafe-v3.png').composite([{input:dial,left:1175,top:98}]).png().toFile('291-cafe-v4.png')
