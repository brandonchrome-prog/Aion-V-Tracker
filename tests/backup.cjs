const assert = require('node:assert/strict');
const html = require('node:fs').readFileSync('app/src/main/assets/index.html','utf8');
const script = html.split('<script>')[1].split('</script>')[0];
const elements = new Map();
function box(id) {
    if (!elements.has(id)) elements.set(id,{style:{},addEventListener(){},setAttribute(){},close(){},showModal(){}});
    return elements.get(id);
}
let saved=null;
const storage={getItem:()=>saved,setItem:(key,text)=>{saved=text}};
const api=new Function('document','localStorage',script+
    '\nreturn {backupJSON,parseBackup,commit,readTrips,reviewTrips,rangeModel,get:()=>state}')( {getElementById:box},storage);
const date='2026-12-24';
const segment={startTime:date+'T12:00:00Z',endTime:date+'T12:25:00Z',
    activity:{topCandidate:{type:'IN_PASSENGER_VEHICLE'},distanceMeters:25000}};
const trips=api.readTrips(JSON.stringify({semanticSegments:[segment,segment]}));
assert.equal(trips.length,1);
const sample={id:'abc',date,km:52,start:70,end:60};
const data={...api.get(),battery:{percent:0,date,time:Date.now(),stale:true},
    settings:{...api.get().settings,publicRate:53.71},importFrom:date,
    drives:[...trips,{km:12,date,route:'Usual',weather:'Dry',family:true}],
    charges:[{date,place:'Public',hours:null,cost:null,energy:20,estimated:false}],
    observations:[sample]};
assert.deepEqual(api.parseBackup(JSON.stringify(data)),data);
const json=api.backupJSON(data);
for (let i=0;i<2;i++) api.commit(api.parseBackup(json),'ok');
assert.deepEqual(JSON.parse(saved),data);
api.reviewTrips(trips,date,date);
assert.match(box('fields').innerHTML,/No new/);
assert.equal(api.rangeModel([{...sample,source:'estimated'}],data.settings).count,0);
for(const bad of ['{','{}','{"semanticSegments":[]}',JSON.stringify({...JSON.parse(json),version:2}),
    ...[{importFrom:'<input>'},{battery:{date,percent:null}},{drives:[...trips,...trips]},
        {charges:[null]},{observations:[{...sample,source:'estimated'}]},
        {settings:{...data.settings,capacity:0}}].map(p=>api.backupJSON({...data,...p}))]) {
    assert.throws(()=>api.commit(api.parseBackup(bad),'bad'));
    assert.deepEqual(JSON.parse(saved),data);
}
storage.setItem=()=>{throw Error('disk full')};
assert.throws(()=>api.commit({...data,drives:[]},'bad'));
assert.deepEqual(api.get(),data);
console.log('Backup, migration, Timeline duplicate and failed restore checks passed.');
