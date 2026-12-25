// Run with @resvg/resvg-js 2.6.2 on the Node module path.
const {Resvg}=require('@resvg/resvg-js');
const fs=require('node:fs'),path=require('node:path');
const root=path.resolve(__dirname,'../src/main/resources/assets/hyperion');
const mark=fs.readFileSync(path.join(__dirname,'wordmark.svg'),'utf8');
// Keep the app tile, UI sprite and wordmark on the same split-bar H.
const h=mark.match(/<path [^>]+\/>/)[0];
const tile=`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100">
<defs>
  <linearGradient id="stone" x2=".28" y2="1">
    <stop stop-color="#343337"/><stop offset="1" stop-color="#131316"/>
  </linearGradient>
  <linearGradient id="rim" x2=".55" y2="1">
    <stop stop-color="#66656a"/><stop offset=".48" stop-color="#363639"/><stop offset="1" stop-color="#232326"/>
  </linearGradient>
</defs>
<rect x=".5" y=".5" width="99" height="99" rx="22" fill="url(#stone)" stroke="url(#rim)"/>
<g transform="translate(50 50) scale(1.375) translate(-24 -36)" fill="#fcfbf7">${h}</g>
</svg>`;
function draw(src,w,dest){
 const image=new Resvg(src,{fitTo:{mode:"width",value:w}}).render().asPng();
 fs.writeFileSync(path.join(root,dest),image);
}
draw(mark,1050,"textures/wordmark.png");
draw(tile,512,"icon.png");
if(process.argv[2]){
 const dir=path.resolve(process.argv[2]);
 fs.mkdirSync(dir,{recursive:true});
 fs.writeFileSync(path.join(dir,'Hyperion-Icon.svg'),tile);
 fs.writeFileSync(path.join(dir,'Hyperion-H.svg'),'<svg xmlns="http://www.w3.org/2000/svg" viewBox="5 13 38 46" fill="#1b1b1d">'+h+'</svg>');
}
draw('<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 4"><defs><linearGradient id="fade"><stop stop-color="white"/><stop offset="1" stop-color="white" stop-opacity="0"/></linearGradient></defs><rect width="512" height="4" fill="url(#fade)"/></svg>',512,'textures/fade.png');
