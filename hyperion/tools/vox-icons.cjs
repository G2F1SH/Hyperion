// Regenerate the 26.4 navigation strip with the same dependencies as icons.cjs.
const fs = require('node:fs');
const path = require('node:path');
const { Resvg } = require('@resvg/resvg-js');
const icons = path.join(path.dirname(require.resolve('lucide-static/package.json')), 'icons');
const out = path.join(__dirname, '../src/mc26.4/resources/assets/hyperion/textures');
const row = ['monitor', 'sun', 'waves', 'cloud', 'palette'].map((id, i) => {
    const svg = fs.readFileSync(path.join(icons, id+'.svg'), 'utf8');
    return svg.slice(svg.indexOf('<svg')).replace('<svg', '<svg x="'+i*24+'"')
        .replace('currentColor', '#ffffff').replace('stroke-width="2"', 'stroke-width="1.9"');
});
const svg = '<svg xmlns="http://www.w3.org/2000/svg" width="'+row.length*24+'" height="24">'+row.join('')+'</svg>';
fs.mkdirSync(out, {recursive:true});
fs.writeFileSync(path.join(out,'vox_nav.png'), new Resvg(svg,{fitTo:{mode:'width',value:row.length*64}}).render().asPng());
