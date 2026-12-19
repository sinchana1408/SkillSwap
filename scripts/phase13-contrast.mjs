import { readFile, writeFile } from 'node:fs/promises';

const css=await readFile('frontend/src/styles.css','utf8');
const blocks=[css.match(/:root\s*\{([^}]+)\}/)?.[1],css.match(/\[data-theme=["']?dark["']?\]\s*\{([^}]+)\}/)?.[1]];
if(blocks.some(b=>!b) || !/\.hero-pattern\s*\{[^}]*rgb\(var\(--primary\) \/ \.14\)/.test(css))
  throw Error('Theme or gradient definition changed. Review the calculation.');
const luminance=rgb=>rgb.map(v=>v/255).map(v=>v<=.04045?v/12.92:((v+.055)/1.055)**2.4)
  .reduce((n,v,i)=>n+v*[.2126,.7152,.0722][i],0);
const ratio=(a,b)=>{const x=luminance(a),y=luminance(b);return (Math.max(x,y)+.05)/(Math.min(x,y)+.05);};
const results=[];
for(const [index,block] of blocks.entries()) {
  const color=name=>{
    const match=block.match(new RegExp('--'+name+':\\s*(\\d+)\\s+(\\d+)\\s+(\\d+)'));
    if(!match) throw Error('Missing theme color '+name);
    return match.slice(1).map(Number);
  };
  const background=color('tint'),primary=color('primary');
  for(const [name,threshold] of [['link',4.5],['ink',3],['muted',4.5]]) {
    let minimum=Infinity;
    for(let step=0;step<=100;step++) {
      const alpha=.14*step/100;
      const blended=background.map((v,i)=>v*(1-alpha)+primary[i]*alpha);
      minimum=Math.min(minimum,ratio(color(name),blended));
    }
    results.push({theme:index?'dark':'light',foreground:name,minimumRatio:+minimum.toFixed(2),threshold,passes:minimum>=threshold});
  }
}
await writeFile('reports/phase13-evidence/hero-contrast.json',JSON.stringify({
  method:'WCAG relative luminance, 101 alpha samples from transparent to 0.14 over the tint background',
  scope:'Dashboard hero CSS tokens only. Visual and assistive-technology review remains necessary.',results
},null,2)+'\n');
if(results.some(r=>!r.passes)) process.exitCode=1;
console.log(JSON.stringify(results));
