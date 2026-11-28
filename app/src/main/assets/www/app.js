var imgs=['01_home','02_conversation','03_camera','04_phrases','05_places','06_history','07_emergency','08_settings'],page=0,sourceLang='th',ocrText='';
var saved=JSON.parse(localStorage.saved||'[]'),history=JSON.parse(localStorage.history||'[]'),places=JSON.parse(localStorage.places||'{"โรงแรม":"","สนามบิน":"","จุดนัดพบ":""}');
var ocrRequestId='';
var dict=[['ห้องน้ำ','请问洗手间在哪里？','ขอถามหน่อยค่ะ ห้องน้ำอยู่ที่ไหน?'],['ราคา','这个多少钱？','อันนี้ราคาเท่าไหร่?'],['โรงแรม','请带我去这家酒店','ช่วยพาฉันไปโรงแรมนี้'],['แท็กซี่','请帮我叫出租车','ช่วยเรียกแท็กซี่ให้หน่อย'],['เช็กอิน','我要办理入住','ฉันต้องการเช็กอิน'],['ช่วยเหลือ','我需要帮助','ฉันต้องการความช่วยเหลือ'],['ขอบคุณ','谢谢','ขอบคุณ'],['ไม่เผ็ด','不要辣','ไม่เผ็ด'],['คิดเงิน','请结账','คิดเงินด้วยค่ะ']];
function go(n){page=n;document.getElementById('screen').src='images/'+imgs[n]+'.webp';draw()}
function hit(x,y,w,h,fn){var b=document.createElement('button');b.className='hit';b.style.cssText='left:'+x+'%;top:'+y+'%;width:'+w+'%;height:'+h+'%';b.onclick=fn;document.getElementById('hotspots').appendChild(b)}
function draw(){var h=document.getElementById('hotspots'),screen=document.getElementById('screen'),chat=document.getElementById('conversationView');h.innerHTML='';if(page===1){screen.classList.remove('hidden');h.classList.add('hidden');chat.classList.remove('hidden');setSource(sourceLang);renderChat();return}else{screen.classList.remove('hidden');h.classList.remove('hidden');chat.classList.add('hidden')}if(page===0){hit(3,57,47,15,function(){go(1)});hit(50,57,47,15,function(){go(2)});hit(3,73,47,15,function(){go(3)});hit(50,73,47,15,function(){go(6)});hit(25,91,25,8,function(){go(5)});hit(72,91,25,8,function(){go(7)})}
if(page>0)hit(1,3,15,8,backPage);
if(page===2){hit(2,88,30,10,function(){App.captureImage()});hit(65,88,32,10,chooseImage);hit(36,87,28,12,function(){App.captureImage()})}
if(page===3){hit(3,18,94,10,searchPhrases);hit(4,24,92,13,showPhraseList);hit(5,39,90,18,showPhraseList);hit(5,58,90,18,showPhraseList);hit(5,77,90,18,showPhraseList)}
if(page===4){hit(15,36,70,9,editPlaces);hit(25,56,68,14,function(){sharePlace('โรงแรม')});hit(25,73,68,14,function(){sharePlace('สนามบิน')});hit(25,89,68,10,function(){sharePlace('จุดนัดพบ')})}
if(page===5){hit(14,93,72,7,function(){history=[];localStorage.history='[]';dialog('<h2>ล้างประวัติแล้ว</h2>')});hit(10,24,80,68,showHistory)}
if(page===6){hit(55,30,43,14,function(){App.dial('110')});hit(55,49,43,14,function(){App.dial('120')});hit(55,67,43,14,function(){App.dial('119')});hit(12,78,78,13,listen)}
if(page===7){hit(10,32,85,12,function(){dialog('<h2>ภาษาและออฟไลน์</h2><p>ดาวน์โหลดโมเดลแปลไทย↔จีนกลางเพื่อใช้แปลได้เมื่อไม่มีอินเทอร์เน็ต</p><button class="btn" onclick="App.downloadModels()">ดาวน์โหลดชุดภาษา</button>')});hit(15,52,78,14,function(){dialog('<h2>เสียงพูด</h2><p>ใช้เสียงภาษาจีนที่ติดตั้งในเครื่อง</p><button class="btn" onclick="App.speak(\'你好\')">ทดลองเสียงจีน</button>')});hit(12,70,85,14,function(){dialog('<h2>การแสดงผล</h2><p>ตัวเลือกจะถูกบันทึกไว้ในเครื่องนี้</p>')})}}
function backPage(){if(page!==0)go(0)}window.backPage=backPage;
function dialog(s){document.getElementById('dialogBody').innerHTML=s;document.getElementById('dialog').classList.remove('hidden')}function closeDialog(){document.getElementById('dialog').classList.add('hidden')}
var chatLog=[],pendingMessage=null;
function setSource(lang){sourceLang=lang;var from=document.getElementById('fromName'),to=document.getElementById('toName'),ff=document.getElementById('fromFlag'),tf=document.getElementById('toFlag');if(from){from.textContent=lang==='th'?'ไทย':'จีนกลาง';to.textContent=lang==='th'?'จีนกลาง':'ไทย';ff.textContent=lang==='th'?'🇹🇭':'🇨🇳';tf.textContent=lang==='th'?'🇨🇳':'🇹🇭'}}
function swapSource(){setSource(sourceLang==='th'?'zh':'th')}
function listen(){var s=document.getElementById('listenStatus'),b=document.getElementById('micButton');if(s){s.textContent='กำลังเตรียมไมโครโฟน…';s.classList.add('active')}if(b)b.classList.add('recording');App.listen(sourceLang)}
function sendTyped(){var input=document.getElementById('messageInput'),value=input.value.trim();if(!value)return;input.value='';input.blur();try{if(window.App&&typeof App.hideKeyboard==='function')App.hideKeyboard()}catch(e){}sendText(value)}
function sendPreset(text){setSource('th');sendText(text)}
function normalizePhrase(text){return String(text||'').normalize('NFC').toLowerCase().replace(/[\s\u200B-\u200D\uFEFF\u00A0.,!?;:，。！？、…“”‘’（）()\[\]{}]/g,'')}
function findOfflinePhrase(text,source){
 var compact=normalizePhrase(text);
 if(source==='th'){
  if(/ห้องน้ำ|ห้องสุขา|ห้องส้วม|สุขา/.test(compact))return ['ห้องน้ำ','你好，请问洗手间怎么走？','ห้องน้ำอยู่ที่ไหน?'];
  if(/ราคา|เท่าไหร่|กี่บาท/.test(compact))return ['ราคา','这个多少钱？','อันนี้ราคาเท่าไหร่?'];
  if(/โรงแรม/.test(compact))return dict.find(function(x){return x[0]==='โรงแรม'});
  if(/แท็กซี่|เรียกรถ/.test(compact))return dict.find(function(x){return x[0]==='แท็กซี่'});
  if(/เช็กอิน|เช็คอิน/.test(compact))return dict.find(function(x){return x[0]==='เช็กอิน'});
  if(/ขอบคุณ/.test(compact))return dict.find(function(x){return x[0]==='ขอบคุณ'});
  if(/ไม่เผ็ด/.test(compact))return dict.find(function(x){return x[0]==='ไม่เผ็ด'});
  if(/คิดเงิน|จ่ายเงิน/.test(compact))return dict.find(function(x){return x[0]==='คิดเงิน'});
  return dict.find(function(x){return compact.indexOf(normalizePhrase(x[0]))>=0});
 }
 return dict.find(function(x){return compact.indexOf(normalizePhrase(x[1]))>=0});
}
function saveToHistory(m,result){var cn=m.source==='th'?result:m.text,th=m.source==='th'?m.text:result;history.unshift({cn:cn,th:th,time:new Date().toLocaleTimeString('th-TH',{hour:'2-digit',minute:'2-digit'})});if(history.length>200)history.length=200;try{localStorage.setItem('history',JSON.stringify(history))}catch(e){history=history.slice(0,50);try{localStorage.setItem('history',JSON.stringify(history))}catch(ignore){}}}
function sendText(text){
 var textValue=String(text||'').trim();if(!textValue)return;
 var direction=/[\u0E00-\u0E7F]/.test(textValue)?'th':(/[\u4E00-\u9FFF]/.test(textValue)?'zh':sourceLang);
 if(pendingMessage){if(pendingMessage.timer)clearTimeout(pendingMessage.timer);pendingMessage.status='error';pendingMessage.error='คำแปลก่อนหน้าตอบกลับช้า ยกเลิกคำขอเดิมแล้ว';pendingMessage=null}
 ocrRequestId='';
 var requestId='chat-'+Date.now()+'-'+Math.random().toString(36).slice(2);
 var msg={text:textValue,source:direction,status:'pending',requestId:requestId};chatLog.push(msg);pendingMessage=msg;renderChat();
 var status=document.getElementById('listenStatus');if(status){status.textContent='กำลังแปล…';status.classList.add('active')}
 var match=findOfflinePhrase(textValue,direction);
 if(match){msg.result=direction==='th'?match[1]:match[2];msg.status='done';pendingMessage=null;renderChat();saveToHistory(msg,msg.result);if(status){status.textContent='แปลแล้ว • ใช้ประโยคพื้นฐาน';status.classList.remove('active')}return}
 msg.timer=setTimeout(function(){if(pendingMessage!==msg)return;msg.status='error';msg.error='แปลไม่สำเร็จภายใน 20 วินาที ตรวจอินเทอร์เน็ตหรือชุดภาษา แล้วลองใหม่';pendingMessage=null;renderChat();if(status){status.textContent='แปลไม่สำเร็จ ลองอีกครั้ง';status.classList.remove('active')}},20000);
 try{App.translate(textValue,direction,requestId)}catch(e){clearTimeout(msg.timer);msg.status='error';msg.error='เปิดบริการแปลไม่สำเร็จ';pendingMessage=null;renderChat();if(status){status.textContent=msg.error;status.classList.remove('active')}}
}
function renderChat(){var box=document.getElementById('chatMessages');if(!box)return;if(!chatLog.length){box.innerHTML='';return}box.innerHTML=chatLog.map(function(m,i){var srcName=m.source==='th'?'ภาษาไทย':'ภาษาจีน',dstName=m.source==='th'?'ภาษาจีน':'ภาษาไทย';var translated=m.status==='pending'?'กำลังแปล…':(m.error||m.result||'');var speech=m.source==='th'?(m.result||''):m.text;var actions=m.status==='pending'?'':'<div class="messageActions"><button onclick="speakEncoded(\''+encodeURIComponent(speech)+'\')">🔊 ฟังเสียง</button><button onclick="saveChat('+i+')">♡ บันทึก</button></div>';return'<article class="chatMessage '+(m.source==='th'?'userMessage':'')+'"><div class="messageLabel">'+srcName+'</div><div class="messageText">'+escapeHTML(m.text)+'</div><div class="translatedText"><div class="messageLabel">'+dstName+'</div>'+escapeHTML(translated)+'</div>'+actions+'</article>'}).join('');box.scrollTop=box.scrollHeight;box.getBoundingClientRect()}
function saveChat(i){var m=chatLog[i];if(!m||!m.result)return;var cn=m.source==='th'?m.result:m.text,th=m.source==='th'?m.text:m.result;save(th,cn)}
function escapeHTML(s){return String(s||'').replace(/[&<>"]/g,function(x){return {'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;'}[x]})}
function speakEncoded(s){App.speak(decodeURIComponent(s))}
function saveEncoded(th,cn){save(decodeURIComponent(th),decodeURIComponent(cn))}
window.lastSpoken='';
window.onSpeechResult=function(s){var b=document.getElementById('micButton');if(b)b.classList.remove('recording');var status=document.getElementById('listenStatus');if(status){status.textContent=s?'ได้ยินแล้ว กำลังแปลเสียง…':'ไม่ได้ยินเสียงพูด ลองอีกครั้ง';status.classList.toggle('active',!!s)}if(s)sendText(s)};
window.onSpeechError=function(message){var b=document.getElementById('micButton'),status=document.getElementById('listenStatus');if(b)b.classList.remove('recording');if(status){status.textContent=message;status.classList.add('active')}};
window.onListeningStatus=function(message){var status=document.getElementById('listenStatus');if(status)status.textContent=message};
window.onTranslationResult=function(out,error,requestId){if(requestId&&requestId===ocrRequestId){var raw=ocrText;ocrText='';ocrRequestId='';if(error){dialog('<h2>อ่านข้อความแล้ว</h2><div class="card">'+escapeHTML(raw)+'</div><p>'+escapeHTML(error)+'</p>');return}showOcrTranslation(raw,out);return}if(!pendingMessage||pendingMessage.requestId!==requestId)return;var m=pendingMessage;if(m.timer)clearTimeout(m.timer);m.status=error?'error':'done';m.error=error||'';m.result=out||'';pendingMessage=null;renderChat();requestAnimationFrame(function(){renderChat()});if(!error)saveToHistory(m,m.result);var s=document.getElementById('listenStatus');if(s){s.textContent=error?'แปลไม่สำเร็จ: '+error:'แปลเรียบร้อย';s.classList.remove('active')}};
function showTranslation(cn,th){history.unshift({cn:cn,th:th,time:new Date().toLocaleTimeString('th-TH',{hour:'2-digit',minute:'2-digit'})});localStorage.history=JSON.stringify(history);dialog('<h2>คำแปล</h2><div class="card"><b>'+escapeHTML(th)+'</b><hr>'+escapeHTML(cn)+'</div><button class="btn" onclick="speakEncoded(\''+encodeURIComponent(cn)+'\')">🔊 ฟังเสียงจีน</button> <button class="btn" onclick="saveEncoded(\''+encodeURIComponent(th)+'\',\''+encodeURIComponent(cn)+'\')">♡ บันทึก</button>')}
function save(th,cn){saved.unshift({th:th,cn:cn});saved=Array.from(new Map(saved.map(function(x){return[x.cn,x]})).values());localStorage.saved=JSON.stringify(saved);toast('บันทึกประโยคแล้ว')}
function showPhraseList(){var s='<h2>ประโยคเที่ยว</h2>';dict.forEach(function(x){s+='<div class="card"><b>'+x[2]+'</b><p>'+x[1]+'</p><button class="btn" onclick="App.speak(\''+x[1]+'\')">ฟังเสียง</button> <button class="btn" onclick="save(\''+x[2]+'\',\''+x[1]+'\')">บันทึก</button></div>'});dialog(s)}
function searchPhrases(){dialog('<h2>ค้นหาประโยค</h2><input class="field" id="q" placeholder="เช่น ห้องน้ำ ราคา โรงแรม"><button class="btn" onclick="runSearch()">ค้นหา</button><div id="results"></div>')}function runSearch(){var q=document.getElementById('q').value,arr=dict.filter(function(x){return x.join(' ').indexOf(q)>=0}),s='';arr.forEach(function(x){s+='<div class="card">'+x[2]+'<br>'+x[1]+' <button class="btn" onclick="App.speak(\''+x[1]+'\')">🔊</button><button class="btn" onclick="save(\''+x[2]+'\',\''+x[1]+'\')">♡</button></div>'});document.getElementById('results').innerHTML=s||'ไม่พบประโยค'}
function showHistory(){dialog('<h2>ประวัติและรายการโปรด</h2><button class="btn" onclick="renderItems(history)">ประวัติ</button> <button class="btn" onclick="renderItems(saved)">รายการโปรด</button><div id="items"></div>');renderItems(history)}function renderItems(a){document.getElementById('items').innerHTML=(a||[]).map(function(x){return'<div class="card">'+(x.th||x.t)+'<br>'+x.cn+' <button class="btn" onclick="App.speak(\''+x.cn+'\')">🔊</button></div>'}).join('')||'<p>ยังไม่มีรายการ</p>'}
function editPlaces(){var s='<h2>บันทึกสถานที่</h2>';Object.keys(places).forEach(function(k){s+='<label>'+k+'</label><input class="field" id="p-'+k+'" placeholder="กรอกที่อยู่" value="'+(places[k]||'')+'">' });s+='<button class="btn" onclick="savePlaces()">บันทึก</button>';dialog(s)}function savePlaces(){Object.keys(places).forEach(function(k){places[k]=document.getElementById('p-'+k).value});localStorage.places=JSON.stringify(places);closeDialog();toast('บันทึกสถานที่แล้ว')}function sharePlace(k){if(!places[k]){editPlaces();return}App.share(k+': '+places[k])}
function chooseImage(){document.getElementById('photo').click()}
function readPhoto(i){if(i.files&&i.files[0]){var r=new FileReader();r.onload=function(){dialog('<h2>กำลังอ่านข้อความจีนจากภาพ…</h2><img id="photoPreview" src="'+r.result+'"><p id="ocrStatus">กรุณารอสักครู่</p>')};r.readAsDataURL(i.files[0])}}
window.onOcrResult=function(text){if(!text){dialog('<h2>อ่านข้อความไม่ได้</h2><p>ลองเลือกภาพที่เห็นตัวอักษรชัดและไม่เอียง</p>');return}ocrText=text;ocrRequestId='ocr-'+Date.now()+'-'+Math.random().toString(36).slice(2);toast('อ่านข้อความได้แล้ว กำลังแปล…');App.translate(text,'zh',ocrRequestId)};
function showOcrTranslation(raw,translated){dialog('<h2>ผลจากภาพ</h2><div class="card"><b>ภาษาจีนที่อ่านได้</b><p>'+escapeHTML(raw)+'</p><hr><b>คำแปลภาษาไทย</b><p>'+escapeHTML(translated)+'</p></div><button class="btn" onclick="speakEncoded(\''+encodeURIComponent(raw)+'\')">🔊 ฟังเสียงจีน</button>')}
window.modelStatus=function(s){toast(s)};
function toast(s){var d=document.createElement('div');d.textContent=s;d.style.cssText='position:absolute;bottom:5%;left:10%;width:80%;text-align:center;background:white;color:#8a3b5c;border-radius:20px;padding:12px;box-shadow:0 3px 15px #aaa';document.getElementById('stage').appendChild(d);setTimeout(function(){d.remove()},1800)}go(0);
