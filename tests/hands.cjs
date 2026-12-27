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
      dashboardReady(){window.isReady=true;window.deskEvent('updates','check|Aatmn 2.4 · Dashboard 1|Up to date.')},
      checkUpdates(){window.checked=true;window.deskEvent('updates','install|Aatmn 2.2 · Dashboard 1|App update available. Android will ask you to confirm.')},
      installUpdate(){window.installRequested=true},
      refreshCalendar(){window.calendarRefreshes=(window.calendarRefreshes||0)+1},
      selectScreen(s){ window.active=s; },
      readState(){return localStorage.getItem('mock')||JSON.stringify({notes:['Test note'],endsAt:0,orbit03:true})},
      saveState(data){localStorage.setItem('mock',data);return true},
      hasVoice(){return location.hash==='#voice'},hasProximity(){return true},gestures(){return localStorage.getItem('hands')==='true'},
      setGestures(value){localStorage.setItem("hands",String(value))},openOnPower(){return localStorage.getItem('open')==='true'},
      cameraGestures(){return localStorage.getItem('camera')==='true'},
      setHandInput(name){this.setGestures(name==='proximity');localStorage.setItem('camera',String(name==='camera'))},
      setOpenOnPower(value){localStorage.setItem("open",String(value))},pulse(){window.pulsed=true},
      listen(){window.spoke=true;window.deskEvent('speech',window.phrase || '')}
    };
    let now=Date.now();
    const RealDate=Date;
    window.advance=ms=>{now+=ms};
    window.Date=class extends RealDate{
      constructor(...args){super(...(args.length ? args : [now]))}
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
assert.equal(await p.getAttribute('main','data-mode'),'today');
for (const clock of ['#germanyClock','#indiaClock']) {
    const time=await p.getAttribute(clock,'aria-label');
    assert.match(time,/^\d\d:\d\d$/);
    assert.deepEqual(await p.locator(clock+' span').allTextContents(),time.split(':'));
    assert(await p.locator(clock).evaluate(el=>
      el.children[0].getBoundingClientRect().bottom<=el.children[1].getBoundingClientRect().top));
}
await p.evaluate(()=>{
    const firstSlot=Math.floor(Date.now()/900000);
    const cards=Array.from({length:288},(_,i)=>[
      'das Beispiel '+i,'example · neuter noun · pl. die Beispiele',
      'Ich zeige dir ein Beispiel.','I’ll show you an example.','Beispiel'
    ]);
    const cases={Beispiel:['Beispiel','Beispiel','Beispiel','Beispiels',
      'Beispiele','Beispiele','Beispielen','Beispiele']};
    deskEvent('vocabulary',JSON.stringify({quarter:{firstSlot,cards,cases}}));
});
assert.equal(await p.textContent('#dailyWord'),'das Beispiel 0');
assert.equal(await p.textContent('#dailyMeaning'),'example');
assert.match(await p.textContent('#dailyGrammar'),/neuter noun/);
await p.evaluate(()=>advance(900000));
await p.waitForFunction(()=>document.getElementById('dailyWord').textContent==='das Beispiel 1');
await p.evaluate(()=>advance(900000-Date.now()%900000+10000));
await p.waitForFunction(()=>document.getElementById('dailyForm').textContent==='Nominativ' &&
  document.getElementById('dailyWord').textContent==='das Beispiel 2');
assert.equal(await p.getAttribute('#formMatrix [aria-current="true"]','data-form'),'Nominativ');
assert.equal(await p.textContent('#dailyWord'),'das Beispiel 2');
assert.equal(await p.locator('#wordCountdown').evaluate(el=>el.value),890);
await p.evaluate(()=>advance(5000));
await p.waitForFunction(()=>document.getElementById('formCountdown').value===5);
assert.equal(await p.textContent('#dailyForm'),'Nominativ');
await p.evaluate(()=>advance(5000));
await p.waitForFunction(()=>document.getElementById('dailyForm').textContent==='Akkusativ');
assert.equal(await p.getAttribute('#formMatrix [aria-current="true"]','data-form'),'Akkusativ');
assert.equal(await p.textContent('#dailyWord'),'das Beispiel 2');
assert.equal(await p.textContent('#dailyExample'),'Ich zeige dir ein Beispiel.');
assert.equal(await p.textContent('#dailyTranslation'),'I’ll show you an example.');
assert.equal(await p.locator('#wordCountdown').evaluate(el=>el.value),880);
await p.evaluate(()=>advance(50000));
await p.waitForFunction(()=>document.getElementById('dailyForm').textContent==='Dativ');
assert.equal(await p.textContent('#dailyExample'),'Ich zeige dir ein Beispiel.');
assert.match(await p.textContent('#dailyWhy'),/^Case practice/);
assert.match(await p.textContent('#dailyWhy'),/die Beispiele → den Beispielen/);
await p.evaluate(()=>{
    advance(900000-Date.now()%900000+30000);
    const firstSlot=Math.floor(Date.now()/900000);
    const cards=Array.from({length:288},()=>[
      'das Beispiel','example · neuter noun','Ich brauche ein Beispiel.','I need an example.','Beispiel'
    ]);
    const cases={Beispiel:['Beispiel','Beispiel','Beispiel','Beispiels',
      'Beispiele','Beispiele','Beispielen','Beispiele']};
    deskEvent('vocabulary',JSON.stringify({quarter:{firstSlot,cards,cases}}));
});
assert.equal(await p.textContent('#dailyForm'),'Perfekt');
assert.equal(await p.textContent('#dailyExample'),'Ich habe ein Beispiel gebraucht.');
await expectVisible('#tenseForms');
await p.evaluate(()=>{
    advance(900000-Date.now()%900000+30000);
    const firstSlot=Math.floor(Date.now()/900000);
    const cards=Array.from({length:288},()=>[
      'der Clou','the trick · masculine noun','Jetzt kommt der Clou.','Here’s the trick.','Clou'
    ]);
    deskEvent('vocabulary',JSON.stringify({quarter:{firstSlot,cards}}));
});
assert.equal(await p.textContent('#dailyForm'),'Perfekt');
assert.equal(await p.textContent('#dailyExample'),'Ich habe den Clou erst am Ende verstanden.');
await p.evaluate(()=>advance(40000));
for (const [label,phrase] of [
    ['Nominativ','der Clou'],['Akkusativ','den Clou'],['Dativ','dem Clou'],['Genitiv','des Clous']
]) {
    await p.waitForFunction(label=>document.getElementById('dailyForm').textContent===label,label);
    assert((await p.textContent('#dailyWhy')).includes(phrase));
    await p.evaluate(()=>advance(10000));
}
await p.setViewportSize({width:640,height:360});
const lessonLayout=await p.evaluate(()=>{
    const lesson=document.querySelector('.germanLesson').getBoundingClientRect();
    const germany=document.querySelector('.germanClock').getBoundingClientRect();
    const india=document.querySelector('.indianClock').getBoundingClientRect();
    return {top:lesson.top,bottom:lesson.bottom,clockBottom:Math.max(germany.bottom,india.bottom),height:innerHeight};
});
assert(lessonLayout.top>=lessonLayout.clockBottom && lessonLayout.bottom<=lessonLayout.height,
    'Lesson should fit below both clocks: '+JSON.stringify(lessonLayout));
await p.setViewportSize({width:912,height:516});
const verbLesson=require('../scripts/german-lessons.json').find(lesson=>lesson[0]==='einkaufen');
await p.evaluate(([word,description,steps])=>{
    advance(900000-Date.now()%900000);
    const firstSlot=Math.floor(Date.now()/900000);
    const cards=Array.from({length:288},()=>[word,description,steps[0][1],steps[0][2],word]);
    deskEvent('vocabulary',JSON.stringify({quarter:{firstSlot,cards,steps:{[word]:steps}}}));
},verbLesson);
const expectedTenses=['Plusquamperfekt','Präteritum','Perfekt','Präsens','Futur I','Futur II'];
await p.evaluate(()=>{deskEvent('remote','pause');advance(20000)});
assert(await p.isVisible('#remoteLessonPaused'));
assert.equal(await p.textContent('#dailyForm'),'Plusquamperfekt');
await p.evaluate(()=>deskEvent('remote','replay'));
assert(!await p.isVisible('#remoteLessonPaused'));
assert.equal(await p.textContent('#dailyForm'),'Plusquamperfekt');
assert.equal(await p.locator('#formCountdown').evaluate(el=>el.value),10);
await p.evaluate(()=>deskEvent('remote','light'));
assert(await p.evaluate(()=>document.body.classList.contains('light')));
await p.evaluate(()=>deskEvent('remote','dark'));
assert.deepEqual(await p.locator('#tenseForms span').evaluateAll(nodes=>nodes.map(node=>node.getAttribute('data-form'))),
  expectedTenses);
for (const tense of expectedTenses.concat(expectedTenses[0])) {
    await p.waitForFunction(tense=>document.getElementById('dailyForm').textContent===tense,tense);
    const step=verbLesson[2].find(step=>step[0]===tense);
    assert.equal(await p.textContent('#dailyExample'),step[1]);
    assert.equal(await p.textContent('#dailyWhy'),step[3]);
    if (tense==='Plusquamperfekt') {
      assert.deepEqual(await p.locator('#dailyExample mark').allTextContents(),['hatte','eingekauft']);
    }
    await p.evaluate(()=>advance(10000));
}
for (const [word,description,steps,showTenses] of [
    ['einkaufen','to shop · verb',[
      ['Präsens','Ich kaufe heute ein.','I’m shopping today.','Ein goes at the end.'],
      ['Perfekt','Ich habe eingekauft.','I’ve done the shopping.','Habe + eingekauft.']
    ],true],
    ['frisch','fresh · adjective',[
      ['Ohne Endung','Das Brot ist frisch.','The bread is fresh.','No ending after ist.'],
      ['Ohne Artikel','Wir haben frisches Brot.','We have fresh bread.','-es marks the neuter accusative.']
    ],false],
    ['heute','today · adverb',[
      ['Zeitangabe','Ich koche heute.','I’m cooking today.','Heute tells you when.'],
      ['Satzanfang','Heute koche ich.','Today I’m cooking.','The verb stays second.']
    ],false]
]) {
    await p.evaluate(([word,description,steps])=>{
      advance(900000-Date.now()%900000+10000);
      const firstSlot=Math.floor(Date.now()/900000);
      const cards=Array.from({length:288},()=>[word,description,steps[0][1],steps[0][2],word]);
      deskEvent('vocabulary',JSON.stringify({quarter:{firstSlot,cards,steps:{[word]:steps}}}));
    },[word,description,steps]);
    const activeStep=showTenses ? steps[0] : steps[1];
    assert.equal(await p.textContent('#dailyExample'),activeStep[1]);
    assert.equal(await p.textContent('#dailyWhy'),activeStep[3]);
    assert.equal(await p.isVisible('#tenseForms'),showTenses);
    assert(!await p.isVisible('#caseMatrix'));
}
await p.click('#themeToggle');
assert(await p.evaluate(()=>document.body.classList.contains('light')));
assert(!await p.isVisible('#handsMenu'));
await p.reload();
assert(await p.evaluate(()=>document.body.classList.contains('light')));
await p.click('#themeToggle');
assert(!await p.evaluate(()=>document.body.classList.contains('light')));
const initialClockCenters=await p.locator('.verticalTime').evaluateAll(clocks=>clocks.map(clock=>{
    const rect=clock.getBoundingClientRect();
    return rect.left+rect.width/2;
}));
await p.evaluate(()=>deskEvent('weather',JSON.stringify({checked:Date.now(),places:[
  {name:'Uppal',temperature:28,code:0,local:false},
  {name:'Nallagandla',temperature:27,code:2,local:false},
  {name:'Paramkudi',temperature:29,code:61,local:false},
  {name:'Current area',temperature:6,code:3,local:true}
]})));
assert.match(await p.textContent('#germanWeather'),/6°C/);
assert.deepEqual(await p.locator('.verticalTime').evaluateAll(clocks=>clocks.map(clock=>{
    const rect=clock.getBoundingClientRect();
    const column=clock.parentNode.parentNode.getBoundingClientRect();
    assertCenter(rect.left+rect.width/2,column.left+column.width/2);
    return rect.left+rect.width/2;
    function assertCenter(actual,expected) {
      if (Math.abs(actual-expected)>1) throw Error('Clock is off center');
    }
})),initialClockCenters);
assert.deepEqual(await p.locator('#weatherStrip .weatherName').allTextContents(),['Uppal','Nallagandla','Paramkudi']);
assert.deepEqual(await p.locator('#weatherStrip .weatherTemp').allTextContents(),['28°C','27°C','29°C']);
await p.setViewportSize({width:640,height:360});
assert(await p.locator('#weatherStrip .weatherTemp').evaluateAll(readings=>readings.every(reading=>{
    const digits=reading.getBoundingClientRect();
    const row=reading.parentNode.getBoundingClientRect();
    return digits.left>=row.left && digits.right<=row.right+.1 && digits.right<=innerWidth;
})),'All temperature digits should fit in each row at Xperia size');
await p.setViewportSize({width:912,height:516});
assert.match(await p.textContent('#weatherDiagnostics'),/Uppal · 28°C · Clear/);
assert(!(await p.textContent('#weatherStrip')).includes('Current area'));
assert(await p.evaluate(()=>{
    const germanWeather=document.querySelector('.boardTop #germanWeather').getBoundingClientRect();
    const germany=document.getElementById('germanyClock').getBoundingClientRect();
    const indianWeather=document.getElementById('weatherStrip').getBoundingClientRect();
    const india=document.getElementById('indiaClock').getBoundingClientRect();
    return germanWeather.bottom<=germany.top && indianWeather.left>=india.right-.1;
}),'Local weather should be in the top bar and India weather should stay outside its clock');
await p.evaluate(()=>deskEvent('weather',JSON.stringify({checked:Date.now(),places:[],
  errors:[{name:'Uppal',message:'Secure connection failed · check phone date'}],
  locationStatus:'Enable Android Location'})));
assert.match(await p.textContent('#weatherDiagnostics'),/Secure connection failed/);
assert.match(await p.textContent('#germanWeather'),/Weather unavailable/);
const order=await p.evaluate(()=>{
  const left=document.querySelector('.germanClock').getBoundingClientRect();
  const centre=document.querySelector('.boardAgenda').getBoundingClientRect();
  const right=document.querySelector('.indianClock').getBoundingClientRect();
  return left.right<=centre.left && centre.right<=right.left;
});
assert(order,'Germany and India should flank the centered schedule');
await p.evaluate(()=>deskEvent('calendar',JSON.stringify({events:[],calendars:0,googleCalendars:0,googleSyncAvailable:false})));
assert.match(await p.textContent('#calendarConnection'),/sync is not installed/);
await p.evaluate(()=>deskEvent('calendar',JSON.stringify({events:[],calendars:0,googleCalendars:0,googleSyncAvailable:true})));
assert.match(await p.textContent('#calendarConnection'),/No calendars synced/);
await p.evaluate(()=>{
  const now=Date.now();
  const day=new Date();
  const midnight=Date.UTC(day.getFullYear(),day.getMonth(),day.getDate());
  deskEvent('calendar',JSON.stringify({events:[
    {title:'Planning',begin:now-38*60000,end:now-8*60000,allDay:false},
    {title:'Check-in',begin:now-60000,end:now+5000,allDay:false},
    {title:'Old all-day event',begin:midnight-86400000,end:midnight,allDay:true},
    {title:'All-day event',begin:midnight,end:midnight+86400000,allDay:true},
    {title:'Review',begin:now+60*60000,end:now+90*60000,allDay:false}
  ]}));
});
await expectVisible('#todayView');
assert.deepEqual(await p.locator('.todayCard strong').allTextContents(),['Check-in','All-day event','Review']);
await p.evaluate(()=>advance(5000));
await p.waitForFunction(()=>document.querySelectorAll('.todayCard').length===2);
assert.deepEqual(await p.locator('.todayCard strong').allTextContents(),['All-day event','Review']);
await p.evaluate(()=>deskEvent('cover','350'));
assert.deepEqual(await p.locator('.todayCard strong').allTextContents(),['All-day event','Review']);
await p.evaluate(()=>deskEvent('cover','350'));
assert.deepEqual(await p.locator('.todayCard strong').allTextContents(),['All-day event','Review']);
await p.evaluate(()=>deskEvent('cover','2800'));
assert.equal(await p.getAttribute('main','data-mode'),'companion');
assert((await state()).dockReady);assert.deepEqual((await state()).notes,['Test note']);
assert(await p.evaluate(()=>Xperia.gestures()&&Xperia.openOnPower()&&isReady));
await expectVisible('#waveBar');
const currentMode=()=>p.getAttribute('main','data-mode');
const highlighted=()=>p.textContent('#modeStage .center strong');
const pickerClosed=async ()=>assert(!await p.isVisible('#modePicker'));
// Replay the sampled stream without a separate native "cover" event.
const sample=async (value,after=0)=>p.evaluate(([v,ms])=>{
  advance(ms);deskEvent('sensors','42,'+v+',0,9,0,0,,,,,,,0');
},[value,after]);
await sample(0);assert.equal(await p.textContent('#proxReading'),'Far');
await sample(1,240);assert.equal(await p.textContent('#proxReading'),'Near');
await sample(1,1200);await sample(0,240);
assert.equal(await p.textContent('#proxReading'),'Far');
await p.waitForTimeout(300);
await expectVisible('#modePicker');assert.equal(await highlighted(),'Home');
await p.evaluate(()=>deskEvent('cover','1450')); // a late callback must not re-select
await expectVisible('#modePicker');
await back();await pickerClosed();
await sample(1,240);await sample(0,480);
await p.waitForTimeout(300);await expectVisible('#handsMenu');await back();
await sample(1,240);await sample(0,480);
await p.evaluate(()=>deskEvent('cover','450'));
await p.waitForTimeout(300);assert.equal(await p.textContent('#handsKeys .picked'),'Timer');
await back();await sample(1,250);await sample(1,4000);
assert(!await p.isVisible('#holdCue'));
assert(await p.evaluate(()=>{advance(11000);return window.aatmnCanUpdate()}));
await sample(0,240);await p.waitForTimeout(250);await pickerClosed();
assert(!await p.isVisible('#handsMenu'));
await p.evaluate(()=>deskEvent('sensorError',''));
assert.equal(await p.textContent('#proxReading'),'Unavailable');
await sample(1,300);await sample(0,1200);await p.waitForTimeout(250);await pickerClosed();
assert.equal(await p.textContent('#proxReading'),'Far');
await gesture(3800);assert(!await p.isVisible('#handsMenu'));await pickerClosed();
await p.evaluate(()=>{
  deskEvent('sensors','42,0,0,0,0,0,,,,,,,0');
  deskEvent('sensors','42,1,0,0,0,0,,,,,,,0');
  advance(1300);deskEvent('sensors','42,1,0,0,0,0,,,,,,,0');
});
assert.equal(await p.textContent('#holdText'),'Release for modes');await pickerClosed();
await p.evaluate(()=>{deskEvent('cover','1300');deskEvent('sensors','42,0,0,0,0,0,,,,,,,0')});
await expectVisible('#modePicker');await back();await pickerClosed();
await gesture(1000);assert.equal(await highlighted(),'Home');
await wave();assert.equal(await highlighted(),'Kitchen');assert.equal(await currentMode(),'companion');
await back();await pickerClosed();assert.equal(await currentMode(),'companion');
await hold();await wave();
assert(!await p.evaluate(()=>{advance(10500);return window.aatmnCanUpdate()}));
await p.waitForSelector('#modePicker',{state:'hidden',timeout:1200});
assert.equal(await currentMode(),'companion');
await hold();await wave();await hold();await pickerClosed();
assert.equal(await currentMode(),'kitchen');
await wave();await pick('Timer');await pick('5 min cooking');
const ends=(await state()).endsAt;assert(ends>0);
const circuit=[['Desk','desk'],['Health','health'],['Night','night'],['Sensor lab','lab'],
  ['Clipboard','clipboard'],['Today','today']];
for(const [title,mode] of circuit){
 await hold();await wave();assert.equal(await highlighted(),title);
 await hold();await pickerClosed();assert.equal(await currentMode(),mode);assert.equal((await state()).endsAt,ends);
}
await back();await wave();await pick('Timer');await pick('End timer');await pick('Confirm');
await hold();
for(let i=0;i<8;i++)await wave();
assert.equal(await highlighted(),'Home');
assert(await p.evaluate(()=>window.closeDeskPanel()));await pickerClosed();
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
await hold();await wave();await back();assert.equal(await currentMode(),'clipboard');
assert(await p.evaluate(()=>!!Exchange.status()));
await expectVisible('#linkUp');await wave();await pick('Session actions');await pick('Send clipboard');await pick('Confirm');assert.equal(await p.textContent('#incoming'),'hello');
await wave();await pick('Session actions');await pick('Stop sharing');await back();await expectVisible('#companion');
await wave();await pick('Settings');await pick('Check now');assert(await p.evaluate(()=>window.checked));await back();await back();
await wave();await pick('Launch Orbit');await expectVisible('#flight');await wave();assert((await p.textContent('#pilotTip')).includes('× 1'));await p.evaluate(()=>window.closeDeskPanel());
await wave();await pick('Launch Orbit');await hold();await expectVisible('#modePicker');
assert(!await p.isVisible('#flight'));await back();await pickerClosed();
await boot('#voice');
await p.evaluate(()=>document.querySelector('#companionTab').click());
const say=async words=>{await p.evaluate(v=>window.phrase=v,words);await wave();await pick('Speak');};
await say('Kitchen mode');assert.equal(await currentMode(),'kitchen');
await say('Switch to Health');assert.equal(await currentMode(),'health');
await wave();await pick('Timer');await pick('2 min stretch');
assert.equal((await state()).kind,'Stretch');await say('Stop timer');await pick('Confirm');
await say('Good night');assert.equal(await currentMode(),'night');
await say('Modes');await expectVisible('#modePicker');await back();await pickerClosed();
await say('Go home');assert.equal(await currentMode(),'companion');
await say('remember my list');assert.equal((await state()).notes[0],'my list');
await say('Focus for 20 minutes.');assert.equal((await state()).total,1200000);
await say('pause');assert((await state()).paused>0);
await say('Stop timer');await pick('Confirm');assert(!(await state()).endsAt);
await say('Desk');await expectVisible('#desk');
await say('Companion');await expectVisible('#companion');
await say('nonsense');await pick('Cancel');await back();
for (const [width,height] of [[640,360],[800,430],[960,492],[375,760]]){
 await p.setViewportSize({width,height});await p.waitForTimeout(150);
 await hold();await wave();await p.waitForTimeout(400);
 const fit=await p.evaluate(()=>{
   const bounds=id=>document.querySelector(id).getBoundingClientRect();
   const name=bounds('.modeTile.center strong'), art=bounds('.modeTile.center canvas');
   return art.height>60 && art.top>=0 && name.bottom<=bounds('#modeHelp').top &&
     name.left>0 && name.right<=innerWidth;
 });
 assert(fit,'Picker fits '+width+'×'+height);await back();
 await wave();
 const layout=await p.evaluate(()=>{const box=document.querySelector('#handsBox');return [box.scrollHeight-box.clientHeight,document.documentElement.scrollWidth-innerWidth]});
 assert.deepEqual(layout,[0,0]);
 await back();
}
// Only setup uses the pointer. Replay front-camera summaries with proximity pinned Near.
await p.setViewportSize({width:640,height:360});
assert(!await p.evaluate(()=>Xperia.cameraGestures()));
const setInput=async input=>{
  await p.click('#controls');
  await p.selectOption('#gesture',input);
  await p.click('#close');
};
await setInput('camera');
assert(await p.evaluate(()=>Xperia.cameraGestures()&&!Xperia.gestures()));
await boot();
await p.evaluate(()=>document.querySelector('#companionTab').click());
assert.equal(await p.inputValue('#gesture'),'camera');
const camera=async text=>p.evaluate(v=>deskEvent('camera',v),text);
const scene='110,160,128,128',palm='40,0,145,112',brightPalm='131,12,149,109',dark='20,5,128,128';
const frames=async (count,values=scene)=>p.evaluate(([n,s])=>{
  for(let i=0;i<n;++i){
    advance(100);
    deskEvent('sensors','42.0,1.0,0,9,0,0,,,,,,,0');
    deskEvent('camera',Date.now()+','+s);
  }
},[count,values]);
const badge=()=>p.textContent('#proxReading');
await camera('starting');
await frames(25,dark);assert.equal(await badge(),'Too dark');
await frames(24);assert.equal(await badge(),'Clear');
await expectVisible('#cameraLamp');
await gesture(1400); // stale proximity duration and its samples must be ignored
await pickerClosed();assert.equal(await badge(),'Clear');
await frames(20);
await frames(1,palm);await frames(5);await pickerClosed();
assert(!await p.isVisible('#handsMenu'));
await frames(14,palm);assert.equal(await badge(),'Palm');
assert.equal(await p.textContent('#holdText'),'Release for modes');
await camera('retrying');await frames(20);await pickerClosed();
await frames(42,palm);await frames(25);await pickerClosed();
assert(!await p.isVisible('#handsMenu'));
await frames(5,palm);await frames(10,brightPalm);await pickerClosed();
assert.equal(await badge(),'Palm');await frames(4);
await expectVisible('#modePicker');assert.equal(await highlighted(),'Home');
await frames(4,palm);await frames(4);assert.equal(await highlighted(),'Kitchen');
await frames(15,palm);await frames(4);assert.equal(await currentMode(),'kitchen');
await frames(4,palm);await frames(4);await expectVisible('#handsMenu');
await frames(27,palm);await frames(4);assert(!await p.isVisible('#handsMenu'));
await frames(27,palm);await frames(4);assert.equal(await currentMode(),'companion');
// Partial occlusions produced by FrameMeterTest. Brightness or motion alone
// must not arm a gesture. A weaker signal during the hold must not re-select.
const partial='104,129,131,124',smaller='106,141,130,125';
const pass=async (n,signal=partial)=>{await frames(n,signal);await frames(4)};
await pass(6,'90,132,128,128'); // exposure change
await pass(6,'110,103,128,128'); // lower detail, same colour
await pass(6,'110,160,134,124'); // colour shift alone
await frames(35);await pass(1);await pass(6,smaller);
await pass(62);assert.equal(await badge(),'Clear');
await pickerClosed();assert(!await p.isVisible('#handsMenu'));
await frames(20);await frames(6,partial);
assert.equal(await badge(),'Palm');
await frames(9,smaller);assert.equal(await badge(),'Palm');
assert.equal(await p.textContent('#holdText'),'Release for modes');
await frames(4);await expectVisible('#modePicker');assert.equal(await highlighted(),'Home');
await pass(5);assert.equal(await highlighted(),'Kitchen');
await pass(15);assert.equal(await currentMode(),'kitchen');
await pass(27);assert.equal(await currentMode(),'companion');
await pass(5);
const settingsAt=(await names()).indexOf('Settings');
assert(settingsAt>=0);
for(let i=0;i<settingsAt;i++) await pass(5);
await pass(15);assert.equal(await p.textContent('#handsKeys .picked'),'Palm range');
await pass(15);assert.equal(await p.textContent('#handsKeys .picked'),'Extended');
await pass(5);assert.equal(await p.textContent('#handsKeys .picked'),'Sensitive');
await pass(15);assert.equal((await state()).palmRange,'sensitive');
await boot();await p.evaluate(()=>document.querySelector('#companionTab').click());assert.equal(await p.inputValue('#palmRange'),'sensitive');
await frames(22);await pass(15,smaller);await expectVisible('#modePicker');
await pass(27,smaller);await pickerClosed();
await p.click('#controls');await p.selectOption('#palmRange','close');await p.click('#close');
await frames(22);await pass(15);await pickerClosed();assert(!await p.isVisible('#handsMenu'));
await pass(15,palm);await expectVisible('#modePicker');await pass(27,palm);await pickerClosed();
console.log('PASS partial palm, weaker mid-hold, exposure, colour, detail, hands-free range changes and close-only fallback');
await camera('unavailable');assert.equal(await badge(),'Unavailable');
assert(!await p.isVisible('#cameraLamp'));
await setInput('off');await frames(20);await frames(15,palm);await frames(5);
assert(!await p.isVisible('#waveBar'));await pickerClosed();
await setInput('proximity');await sample(0);assert.equal(await badge(),'Far');
await hold();await expectVisible('#modePicker');
assert.deepEqual(errors,[]);
console.log('PASS camera opt-in, stuck proximity, darkness, flicker, interrupted and long holds, auto-exposure, Kitchen, Back and opt-out');
console.log('PASS seven modes, cancel, expiry, timer continuity, touch-free menus, spelling, notes, tasks, lab, clipboard, settings, Orbit, optional speech, sizing');
}finally{await browser.close()}
})().catch(err=>{console.error(err);process.exitCode=1;});
