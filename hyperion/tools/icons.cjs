// Optional regeneration. Pre-rendered sprites are included in this project.
const fs = require('node:fs');
const path = require('node:path');
const {Resvg} = require('@resvg/resvg-js');
const lib = path.dirname(require.resolve('lucide-static/package.json'));
const names = {
  glass: 'droplet', paint: 'paintbrush', opacity: 'blend', moon: 'moon', preview: 'eye',
  blur: 'aperture', motion: 'wind', reset: 'rotate-ccw', check: 'check',
  plus: 'plus', minus: 'minus', search: 'search', x: 'x', chev: 'chevron-down',
  gauge:'gauge',potion:'flask-conical',pin:'map-pin',compass:'compass',speedometer:'activity',
  signal:'signal',timer:'timer',align:'align-start-vertical',size:'scaling',pick:'pickaxe',heart:'heart-pulse',
  keyboard:'keyboard',puzzle:'puzzle',next:'chevron-right',back:'arrow-left',gamepad:'gamepad-2',
  pointer:'mouse-pointer',binoculars:'binoculars',languages:'languages',volume:'volume-2',
  chat:'message-square',access:'accessibility',activity:'activity',
  map:'map',target:'crosshair',clock:'clock-3',sunset:'sunset',biome:'trees',
  star:'star',saved:'star',wheel:'disc-3',layout:'move',snap:'magnet',undo:'undo-2',
  privacy:'eye-off',shield:'shield-alert',bell:'bell-ring',font:'type',expand:'scan',
  north:'navigation-2',rotate:'rotate-cw',tick:'check-check',zoom:'zoom-in',dotAim:'scan-eye',
  tune:'settings-2',lineWidth:'align-justify',armor:'shirt',closeAll:'circle-x',lock:'lock-keyhole',
  music:'music-2',album:'disc-3',lyrics:'captions',delay:'timer',folder:'folder-open',
  progress:'list-music',audio:'audio-lines',flame:'flame',footprints:'footprints',
  healthLimit:'heart',airWaves:'waves',food:'drumstick',portal:'arrow-left-right',guard:'shield-check',
  brick:'brick-wall',boxes:'boxes',bag:'backpack',
  atlas:'map',radar:'radar',recipes:'book-open-text',flag:'flag-triangle-right',
  mapGear:'settings',mapCamera:'locate-fixed',mapPlayers:'users',mapRoute:'waypoints',
  mapArea:'grid-2x2',mapMode:'mountain',mapWorld:'layers',mapExport:'download',
  mapHop:'move-up-right',mapNorth:'navigation-2',mapZoom:'zoom-in',mapMarker:'map-pin'
};
const dir = path.join(__dirname,'icons');
fs.mkdirSync(dir,{recursive:true});
fs.copyFileSync(path.join(lib,'LICENSE'), path.join(__dirname,'../src/main/resources/assets/hyperion/ui/LICENCE-Lucide.txt'));
for(const [dst,key] of Object.entries(names)){
  const svg=fs.readFileSync(path.join(lib,'icons',key+'.svg'),'utf8')
              .replace('currentColor','#ffffff').replace('stroke-width="2"', 'stroke-width="1.9"');
  const art=['saved','north'].includes(dst) ? svg.replace('fill="none"', 'fill="#ffffff"') : svg;
  const png=new Resvg(art,{fitTo:{mode:'width',value:192}}).render().asPng();
  fs.writeFileSync(path.join(dir,dst+'.png'),png);
}
