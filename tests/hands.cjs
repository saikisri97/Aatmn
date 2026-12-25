// Run with Node, playwright-core and Chrome. All controls use sensor or voice events.
const {chromium} = require('playwright-core');
const {pathToFileURL} = require('node:url');
const assert = require('node:assert/strict');
const root = require('node:path').resolve(__dirname, '..');
const file = pathToFileURL(root+'/Aatmn.html').href;
(async()=>{
const browser=await chromium.launch({channel:'chrome',headless:true,chromiumSandbox:true,ignoreDefaultArgs:['--headless=old'],args:['--headless=new']});
try {
const p=await browser.newPage({viewport:{width:912,height:516}});
const errors=[];
p.setDefaultTimeout(2200);
p.on('pageerror',err=>{errors.push(err.message);console.error(err.message)});
await p.addInitScript(()=>{
    let text='',rev=0,live=false;
    window.Exchange={
      start(){live=true;return ''},status(){return live?'http://192.0.2.1:18043|56322118|784|'+rev:''},
      stop(){live=false},read(){return rev+'\n'+text},paste(){return 'hello'},copy(v){window.copied=v},
      send(r,v){if(r!==rev)return 409;text=v;rev++;return 200}
    };
    window.Xperia={
      dashboardReady(){window.isReady=true;window.deskEvent('updates','check|Aatmn 2.2 · Dashboard 4|Up to date.')},
      checkUpdates(){window.checked=true;window.deskEvent('updates','install|Aatmn 2.2 · Dashboard 1|App update available. Android will ask you to confirm.')},
      installUpdate(){window.installRequested=true},
      selectScreen(s){ window.active=s; },
      readState(){return localStorage.getItem('mock')||JSON.stringify({notes:['Test note'],endsAt:0,orbit03:true})},
      saveState(data){localStorage.setItem('mock',data);return true},
      hasVoice(){return location.hash==='#voice'},hasProximity(){return true},gestures(){return localStorage.getItem('hands')==='true'},
      setGestures(value){localStorage.setItem("hands",String(value))},openOnPower(){return localStorage.getItem('open')==='true'},
      setOpenOnPower(value){localStorage.setItem("open",String(value))},pulse(){window.pulsed=true},
      listen(){window.spoke=true;window.deskEvent('speech',window.phrase || '')}
    };
    let now=Date.now();
    const RealDate=Date;
    window.advance=ms=>{now+=ms};
    window.Date=class extends RealDate{
      constructor(n){super(n===undefined?now:n)}
      static now(){return now}
    }
});

const expectVisible=async id=>assert(await p.isVisible(id),id+' hidden');
const state=()=>p.evaluate(()=>JSON.parse(localStorage.getItem('mock')));
const boot=async (hash='')=>{
 await p.goto(file+hash);
 await p.reload();
 await p.evaluate(()=>{deskEvent('power','Charging|42')});
};
const gesture=ms=>p.evaluate(ms=>{
 const sample=covered=>deskEvent('sensors','42,'+covered+',0,9,0,0,,,,,,,0');
 const lab=window.active==='lab';
 sample(0);advance(250);sample(1);advance(ms-60);sample(1);advance(60);
 if(!lab)deskEvent('cover',String(ms));
 sample(0);advance(400);
},ms);
const wave=()=>gesture(350), hold=()=>gesture(1450), back=()=>gesture(2850);
const names=()=>p.locator('#handsKeys button').allTextContents();
const pick=async label=>{
 await expectVisible('#handsMenu');
 const choices=await names(),pos=choices.indexOf(label);
 assert(pos>=0,label+' missing in '+choices);
 const focus=await p.textContent('#handsKeys .picked');
 let times=(pos-choices.indexOf(focus)+choices.length)%choices.length;
 for(let i=0;i<times;i++)await wave();
 assert.equal(await p.textContent('#handsKeys .picked'),label);
 await hold();
};
await boot();await p.waitForTimeout(300);
assert((await state()).dockReady);assert.deepEqual((await state()).notes,['Test note']);
assert(await p.evaluate(()=>Xperia.gestures()&&Xperia.openOnPower()&&isReady));
await expectVisible('#waveBar');
await gesture(3800);assert(!await p.isVisible('#handsMenu'));
await wave();assert(!(await names()).includes('Speak'));
await pick('Notebook');await pick('New note');
await pick('A – F');await pick('B');await pick('g – l');await pick('i');await pick('Save');
assert.equal((await state()).notes[0],'Bi');
await wave();await pick('Notebook');await pick('Set as step');assert.equal((await state()).step,'Bi');
await wave();await pick('Notebook');await pick('Delete');await hold();assert.equal((await state()).notes.length,2);
await back();await back();
await wave();await pick('Next step');await pick('Mark done');assert.equal((await state()).step,'');assert.equal((await state()).notes[0],'Done · Bi');
await wave();await pick('Desk');await wave();await pick('Timer');await pick('5 min focus');assert((await state()).endsAt>0);
await wave();await pick('Timer');await pick('Pause');assert((await state()).paused>0);
await wave();await pick('Timer');await pick('Resume');assert((await state()).endsAt>0);
await wave();await pick('Timer');await pick('End timer');await pick('Confirm');assert(!(await state()).endsAt);
await wave();await pick('Sensor lab');await expectVisible('#lab');
await wave();await pick('Next sensor');assert.equal(await p.textContent('#metric'),'Light');
await wave();await pick('Freeze');assert.equal(await p.textContent('#freeze'),'Live');
await wave();await pick('Clipboard');await expectVisible('#clipboard');await wave();await pick('Start sharing');await pick('Confirm');
await expectVisible('#linkUp');await wave();await pick('Session actions');await pick('Send clipboard');await pick('Confirm');assert.equal(await p.textContent('#incoming'),'hello');
await wave();await pick('Session actions');await pick('Stop sharing');await back();await expectVisible('#companion');
await wave();await pick('Settings');await pick('Check now');assert(await p.evaluate(()=>window.checked));await back();await back();
await wave();await pick('Launch Orbit');await expectVisible('#flight');await wave();assert((await p.textContent('#pilotTip')).includes('× 1'));await p.evaluate(()=>window.closeDeskPanel());
await boot('#voice');
const say=async words=>{await p.evaluate(v=>window.phrase=v,words);await wave();await pick('Speak');};
await say('remember my list');assert.equal((await state()).notes[0],'my list');
await say('Focus for 20 minutes.');assert.equal((await state()).total,1200000);
await say('pause');assert((await state()).paused>0);
await say('Stop timer');await pick('Confirm');assert(!(await state()).endsAt);
await say('Desk');await expectVisible('#desk');
await say('Companion');await expectVisible('#companion');
await say('nonsense');await pick('Cancel');await back();
for (const [width,height] of [[640,360],[800,430],[960,492],[375,760]]){
 await p.setViewportSize({width,height});await p.waitForTimeout(150);
 await wave();
 const layout=await p.evaluate(()=>{const box=document.querySelector('#handsBox');return [box.scrollHeight-box.clientHeight,document.documentElement.scrollWidth-innerWidth]});
 assert.deepEqual(layout,[0,0]);
 await back();
}
assert.deepEqual(errors,[]);
console.log('PASS migration, touch-free menus, spelling, notes, tasks, timers, lab, clipboard, settings, Orbit, optional speech, sizing');
}finally{await browser.close()}
})().catch(err=>{console.error(err);process.exitCode=1;});
