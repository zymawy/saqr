// Lists every English string passed to t('...') so the Arabic table can be checked.
const fs=require('fs');const dir=__dirname+'/../js/';const set=new Set();
for(const f of fs.readdirSync(dir)){ if(f==='i18n.js')continue; const s=fs.readFileSync(dir+f,'utf8');
 for(const m of s.matchAll(/\bt\('((?:[^'\\]|\\.)*)'\)/g)) set.add(m[1]);
 for(const m of s.matchAll(/'((?:[A-Z][^'\\]{2,90}))'/g)) set.add(m[1]);
}
console.log([...set].sort().join('\n'));
