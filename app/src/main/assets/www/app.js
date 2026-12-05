function readList(key){try{var v=JSON.parse(localStorage.getItem(key)||'[]');return Array.isArray(v)?v:[]}catch(e){return[]}}
var imgs=['01_home','02_conversation','03_camera','04_phrases','05_places','06_history','07_emergency','08_settings'],page=0,sourceLang='th',ocrText='',currentArchiveItems=[];
var saved=readList('saved'),translationHistory=readList('history'),places=readPlaces();
var ocrRequestId='';
var dict=[['ห้องน้ำ','请问洗手间在哪里？','ขอถามหน่อยค่ะ ห้องน้ำอยู่ที่ไหน?'],['ราคา','这个多少钱？','อันนี้ราคาเท่าไหร่?'],['โรงแรม','请带我去这家酒店','ช่วยพาฉันไปโรงแรมนี้'],['แท็กซี่','请帮我叫出租车','ช่วยเรียกแท็กซี่ให้หน่อย'],['เช็กอิน','我要办理入住','ฉันต้องการเช็กอิน'],['ช่วยเหลือ','我需要帮助','ฉันต้องการความช่วยเหลือ'],['ขอบคุณ','谢谢','ขอบคุณ'],['ไม่เผ็ด','不要辣','ไม่เผ็ด'],['คิดเงิน','请结账','คิดเงินด้วยค่ะ'],['ฉันกินมังสวิรัติ','我吃素。','ฉันกินมังสวิรัติค่ะ'],['ฉันกินเจ','我食素，不吃肉、海鲜、鸡蛋和奶，也不吃五辛（葱、蒜、韭菜、洋葱等）。','ฉันกินเจ ไม่กินเนื้อสัตว์ อาหารทะเล ไข่ นม หอม กระเทียม กุยช่าย และหัวหอมค่ะ'],['ฉันกินวีแกน','我吃纯素，不吃任何动物性食品，包括肉、海鲜、鸡蛋和奶。','ฉันกินวีแกน ไม่กินผลิตภัณฑ์จากสัตว์ รวมทั้งเนื้อ อาหารทะเล ไข่ และนมค่ะ'],['อาหารเจ','素食','อาหารเจ'],['เมนูเจ','素食菜单','เมนูอาหารเจ'],['อาหารมังสวิรัติ','素食','อาหารมังสวิรัติ'],['อาหารวีแกน','纯素食','อาหารวีแกน'],['ร้านอาหารเจ','素食餐厅','ร้านอาหารเจ'],['ร้านอาหารมังสวิรัติ','素食餐厅','ร้านอาหารมังสวิรัติ'],['ร้านอาหารวีแกน','纯素餐厅','ร้านอาหารวีแกน'],['เมนูนี้คนกินเจกินได้ไหม','我食素，这道菜我可以吃吗？','เมนูนี้คนกินเจกินได้ไหมคะ'],['จานนี้เป็นอาหารเจไหม','这道菜是素食吗？','อาหารจานนี้เป็นอาหารเจไหมคะ'],['จานนี้เป็นมังสวิรัติไหม','这道菜是素食的吗？','อาหารจานนี้เป็นมังสวิรัติไหมคะ'],['จานนี้เป็นวีแกนไหม','这道菜是纯素的吗？','อาหารจานนี้เป็นวีแกนไหมคะ'],['มีอาหารเจไหม','有素食吗？','มีอาหารเจไหมคะ'],['มีอาหารมังสวิรัติไหม','有素食菜吗？','มีอาหารมังสวิรัติไหมคะ'],['มีอาหารวีแกนไหม','有纯素菜吗？','มีอาหารวีแกนไหมคะ'],['จานนี้มีอะไรบ้าง','这道菜里都有什么？','จานนี้มีส่วนผสมอะไรบ้างคะ'],['จานนี้มีเนื้อสัตว์ไหม','这道菜里有肉吗？','จานนี้มีเนื้อสัตว์ไหมคะ'],['จานนี้มีอาหารทะเลไหม','这道菜里有海鲜吗？','จานนี้มีอาหารทะเลไหมคะ'],['จานนี้มีไข่หรือนมไหม','这道菜含鸡蛋或奶吗？','จานนี้มีไข่หรือนมไหมคะ'],['ไม่ใส่เนื้อ ไข่ หรือนม','请不要放肉、鸡蛋或奶。','กรุณาไม่ใส่เนื้อสัตว์ ไข่ หรือนมค่ะ'],['ไม่ใส่น้ำมันหมู น้ำซุปไก่ น้ำมันหอย','请不要用猪油、鸡汤、鱼露或蚝油。','กรุณาไม่ใช้น้ำมันหมู น้ำซุปไก่ น้ำปลา หรือน้ำมันหอยค่ะ'],['ไม่ใส่หอม กระเทียม กุยช่าย','请不要放葱、蒜、韭菜和洋葱。','กรุณาไม่ใส่ต้นหอม กระเทียม กุยช่าย หรือหัวหอมค่ะ'],['ช่วยแนะนำอาหารเจ','请给我推荐一道斋菜。','ช่วยแนะนำอาหารเจให้หน่อยค่ะ'],['ขอดูเมนูเจ','请给我看一下斋菜菜单。','ขอดูเมนูอาหารเจหน่อยค่ะ'],['น้ำซุปนี้เป็นเจไหม','这个汤底是纯素的吗？','น้ำซุปนี้เป็นอาหารเจไหมคะ'],['ผักฉุน 5 อย่าง','五辛','ผักฉุน 5 อย่าง'],['ผักฉุน 5 อย่างมีไหม','请问有五辛吗？','มีผักฉุน 5 อย่างไหมคะ'],['ผักฉุน 5 อย่างมีอะไรบ้าง','请问五辛包括哪些？','ผักฉุน 5 อย่างมีอะไรบ้างคะ'],['ฉันไม่กินผักฉุน 5 อย่าง','我不吃五辛。','ฉันไม่กินผักฉุน 5 อย่างค่ะ'],['ไม่ใส่ผักฉุน 5 อย่าง','请不要放五辛。','กรุณาไม่ใส่ผักฉุน 5 อย่างค่ะ']];
function readPlaces(){try{return Object.assign({'โรงแรม':'','สนามบิน':'','จุดนัดพบ':''},JSON.parse(localStorage.places||'{}'))}catch(e){return {'โรงแรม':'','สนามบิน':'','จุดนัดพบ':''}}}
var cameraTimer=0, archiveKind='history', phraseCategory='all', placeKeys=['โรงแรม','สนามบิน','จุดนัดพบ'];
function go(n){
 if(!Number.isInteger(n)||n<0||n>=imgs.length)return;
 clearTimeout(cameraTimer); if(window.App&&page===2&&n!==2)App.stopLiveCamera();
 page=n; var stage=document.getElementById('stage');stage.querySelectorAll('.themeToast').forEach(function(x){x.remove()});stage.dataset.page=n;
 document.getElementById('screen').src='images/'+imgs[n]+'.webp';draw();
 if(n===2&&window.App)cameraTimer=setTimeout(startThemeCamera,120);
}
function startThemeCamera(){
 if(page!==2||!window.App)return;
 var b=document.getElementById('liveSlot').getBoundingClientRect();
 if(typeof App.startLiveCameraIn==='function')App.startLiveCameraIn(b.left/innerWidth,b.top/innerHeight,b.width/innerWidth,b.height/innerHeight);
 else App.startLiveCamera();
}
function hit(x,y,w,h,label,fn,tab){
 var b=document.createElement('button');b.className='hit';b.style.cssText='left:'+x+'%;top:'+y+'%;width:'+w+'%;height:'+h+'%';
 b.type='button';b.setAttribute('aria-label',label);if(tab!=null)b.setAttribute('aria-pressed',String(tab));b.onclick=fn;document.getElementById('hotspots').appendChild(b);return b;
}
function draw(){
 var h=document.getElementById('hotspots'), chat=document.getElementById('conversationView'), content=document.getElementById('themeContent');
 h.innerHTML='';content.innerHTML='';chat.classList.toggle('hidden',page!==1);
 if(page===1)hit(5,7,15,5.8,'ย้อนกลับ',backPage);
 else if(page>0)hit(1,page===3?1:5,16,7,'ย้อนกลับ',backPage);
 if(page===0){
 [[0,31,47,20,'สนทนา',1],[58,36.7,41,16,'แปลจากกล้อง',2],
 [1,71.5,21,14,'วลีท่องเที่ยว',3],[22,71.5,19,14,'สถานที่ของฉัน',4],[41,71.5,19,14,'ประวัติและรายการโปรด',5],
 [60,71.5,19,14,'ฉุกเฉิน',6],[79,71.5,20,14,'ตั้งค่า',7]].forEach(function(o){hit(o[0],o[1],o[2],o[3],o[4],function(){go(o[5])})});
 }
 if(page===1){setSource(sourceLang);renderChat()}
 if(page===2){
   content.innerHTML='<div id="liveSlot"></div><section id="cameraPanel" aria-live="polite"><p id="cameraStatus"></p><div id="cameraResult"></div></section><div id="capturedSlot"><img id="cameraPreview" alt="ภาพที่เลือก"></div>';
   hit(7,57.2,22,10,'เลือกภาพจากอัลบั้ม',chooseImage);
   hit(34,57.5,31,10,'ถ่ายภาพ',function(){if(window.App)App.captureImage()});
 }
 if(page===3){
   content.innerHTML='<label class="themeSearch"><input id="phraseQuery" aria-label="ค้นหาวลี" placeholder="ค้นหาวลี"></label><section id="themePhrases" class="themeList" aria-live="polite"></section>';
   var q=document.getElementById('phraseQuery');q.addEventListener('input',function(){phraseCategory='all';renderThemePhrases()});
   var tabs=[['เดินทาง','travel'],['โรงแรม','hotel'],['อาหารเจ','food'],['ฉุกเฉิน','sos']];
   tabs.forEach(function(t,i){hit(2+i*24.4,39,23,11,t[0],function(){q.value='';phraseCategory=phraseCategory===t[1]?'all':t[1];renderThemePhrases()})});
   renderThemePhrases();
 }
 if(page===4){
   hit(79,34,16,7,'แก้ไขโรงแรม',function(){editOnePlace(0)});
   hit(8,41,59,8,'ดูหรือเพิ่มที่อยู่โรงแรม',function(){viewPlace(0)});
   hit(71,41,21,8,'แชร์ที่อยู่โรงแรม',function(){shareOrEdit(0)});
   hit(5,56,72,11,'ดูที่อยู่สนามบิน',function(){viewPlace(1)});
   hit(79,56,16,11,'แก้ไขสนามบิน',function(){editOnePlace(1)});
   hit(5,70,72,11,'ดูที่อยู่จุดนัดพบ',function(){viewPlace(2)});
   hit(79,70,16,11,'แก้ไขจุดนัดพบ',function(){editOnePlace(2)});
   if(places[placeKeys[0]]){var a=content.appendChild(document.createElement('span'));a.className='addressCaption';a.textContent=places[placeKeys[0]]}
 }
 if(page===5){
   content.innerHTML='<section id="themeArchive" class="themeList" aria-live="polite"></section>';
   hit(7,23,43,8,'ประวัติ',function(){archiveKind='history';draw()},archiveKind==='history');
   hit(51,23,43,8,'รายการโปรด',function(){archiveKind='saved';draw()},archiveKind==='saved');
   renderThemeArchive();
 }
 if(page===6){
   [[30,'110','ตำรวจ'],[45,'120','รถพยาบาล'],[60.5,'119','ดับเพลิง']].forEach(function(o){hit(6,o[0],89,13,o[2]+' '+o[1],function(){if(window.App)App.dial(o[1])})});
   hit(5,78,91,13,'พูดขอความช่วยเหลือ',function(){if(window.App)App.speak('请帮帮我，我需要帮助。')});
 }
 if(page===7){
   hit(57,38,36,8,'ดาวน์โหลดชุดภาษาไทย',function(){downloadThemeLanguage('th')});
   hit(57,47,36,8,'ดาวน์โหลดชุดภาษาจีนกลาง',function(){downloadThemeLanguage('zh')});
   hit(54,68,39,8,'ฟังตัวอย่างเสียงภาษาจีน',function(){if(window.App)App.speak('你好，欢迎来到中国。')});
 }
}
function backPage(){var d=document.getElementById('dialog');if(!d.classList.contains('hidden'))closeDialog();else if(page!==0)go(0)}window.backPage=backPage;
function downloadThemeLanguage(l){if(!window.App)return;toast('กำลังดาวน์โหลดชุดภาษา…');if(typeof App.downloadLanguage==='function')App.downloadLanguage(l);else App.downloadModels()}
function elButton(label,glyph,fn){var b=document.createElement('button');b.className='miniAction';b.type='button';b.setAttribute('aria-label',label);b.textContent=glyph;b.onclick=fn;return b}
function appendRow(root,th,cn,allowSave){
 var card=document.createElement('article');card.className='themeRow';
 var text=document.createElement('div');text.className='themeRowText';var t=text.appendChild(document.createElement('b'));t.textContent=th;var c=text.appendChild(document.createElement('div'));c.lang='zh-Hans';c.textContent=cn;
 card.appendChild(text);if(cn)card.appendChild(elButton('ฟังเสียง','♪',function(){if(window.App)App.speak(cn)}));
 if(allowSave)card.appendChild(elButton('บันทึกในรายการโปรด','♡',function(){save(th,cn)}));
 root.appendChild(card);
}
function renderThemePhrases(){
 var root=document.getElementById('themePhrases'),q=normalizePhrase(document.getElementById('phraseQuery').value);root.innerHTML='';root.scrollTop=0;
 var actual=dict.filter(function(x,i){return (!q||normalizePhrase(x.join(' ')).indexOf(q)>=0)&&(phraseCategory==='all'||phraseCategory==='travel'&&i<=7||phraseCategory==='hotel'&&(i===2||i===4)||phraseCategory==='food'&&i>=7||phraseCategory==='sos'&&i===5)});
 actual.forEach(function(x){appendRow(root,x[2],x[1],true)});
 if(!actual.length)root.textContent='ไม่พบวลี';
}
function renderThemeArchive(){
 var root=document.getElementById('themeArchive'),isSaved=archiveKind==='saved',data=readList(isSaved?'saved':'history');
 if(!data.length){root.textContent=isSaved?'ยังไม่มีรายการโปรด':'ยังไม่มีประวัติการแปล';return}
 data.forEach(function(x){appendRow(root,x.th||x.t||'',x.cn||'',!isSaved)});
}
function editOnePlace(i){
 var key=placeKeys[i];dialog('<h2>'+key+'</h2><label for="placeEdit">ที่อยู่</label><textarea class="field" id="placeEdit" rows="4" placeholder="กรอกที่อยู่"></textarea><button class="btn" id="placeSave">บันทึก</button>');
 document.getElementById('placeEdit').value=places[key]||'';
 document.getElementById('placeSave').onclick=function(){places[key]=document.getElementById('placeEdit').value.trim();localStorage.setItem('places',JSON.stringify(places));closeDialog();draw();toast('บันทึกที่อยู่แล้ว')};
}
function viewPlace(i){
 var key=placeKeys[i];if(!places[key]){editOnePlace(i);return}
 dialog('<h2>'+key+'</h2><div class="card themeAddress">'+escapeHTML(places[key])+'</div><button class="btn" onclick="shareOrEdit('+i+')">แชร์</button> <button class="btn" onclick="editOnePlace('+i+')">แก้ไข</button>');
}
function shareOrEdit(i){var k=placeKeys[i];if(!places[k])editOnePlace(i);else if(window.App)App.share(k+': '+places[k])}
function dialog(s){document.getElementById('dialogBody').innerHTML=s;document.getElementById('dialog').classList.remove('hidden')}function closeDialog(){document.getElementById('dialog').classList.add('hidden')}
var chatLog=[],pendingMessage=null;
function setSource(lang){
 sourceLang=lang;
 var names=lang==='th'?['ไทย','จีนกลาง']:['จีนกลาง','ไทย'];
 ['fromName','toName','inputLang','resultLang'].forEach(function(id,i){var e=document.getElementById(id);if(e){e.textContent=names[i%2];e.setAttribute('lang-length',names[i%2]==='จีนกลาง'?'long':'short')}});
}
function swapSource(){setSource(sourceLang==='th'?'zh':'th')}
function listen(){if(!window.App)return;var s=document.getElementById('listenStatus'),b=document.getElementById('micButton');if(s){s.textContent='กำลังเตรียมไมโครโฟน…';s.classList.add('active')}if(b)b.classList.add('recording');App.listen(sourceLang)}
function sendTyped(){var input=document.getElementById('messageInput'),value=input.value.trim();if(!value)return;input.value='';input.blur();try{if(window.App&&typeof App.hideKeyboard==='function')App.hideKeyboard()}catch(e){}sendText(value)}
function sendPreset(text){setSource('th');sendText(text)}
function normalizePhrase(text){return String(text||'').normalize('NFC').toLowerCase().replace(/[\s\u200B-\u200D\uFEFF\u00A0.,!?;:，。！？、…“”‘’（）()\[\]{}]/g,'')}
function findOfflinePhrase(text,source){
 var compact=normalizePhrase(text);
 function exactOrPolite(key){var k=normalizePhrase(key);return compact===k||compact===k+'ค่ะ'||compact===k+'คะ'||compact===k+'ครับ'||compact===k+'นะคะ'}
 if(source==='th'){
  var eatingQuestion=/กิน(?:อันนี้|จานนี้|เมนูนี้|อาหารนี้|สิ่งนี้)?ได้(?:ไหม|มั้ย|หรือเปล่า|หรือไม่)/.test(compact);
  if(/ผักฉุน.*(?:5|ห้า)|(?:5|ห้า).*ผักฉุน/.test(compact)){if(/อะไรบ้าง|มีอะไร/.test(compact))return ['ผักฉุน 5 อย่างมีอะไรบ้าง','请问五辛包括哪些？','ผักฉุน 5 อย่างมีอะไรบ้างคะ'];if(/ไม่ใส่|ห้ามใส่|ไม่กิน|ไม่เอา/.test(compact))return ['ไม่ใส่ผักฉุน 5 อย่าง','请不要放五辛。','กรุณาไม่ใส่ผักฉุน 5 อย่างค่ะ'];if(/มี|ใส่|กิน/.test(compact))return ['ผักฉุน 5 อย่างมีไหม','请问有五辛吗？','มีผักฉุน 5 อย่างไหมคะ'];return ['ผักฉุน 5 อย่าง','五辛','ผักฉุน 5 อย่าง'];}
  if((compact.indexOf('กินเจ')>=0||compact.indexOf('คนกินเจ')>=0)&&eatingQuestion)return ['เมนูนี้คนกินเจกินได้ไหม','我食素，这道菜我可以吃吗？','เมนูนี้คนกินเจกินได้ไหมคะ'];
  if(compact.indexOf('มังสวิรัติ')>=0&&eatingQuestion)return ['ฉันกินมังสวิรัติ','我吃素，这道菜我可以吃吗？','ฉันกินมังสวิรัติ อาหารจานนี้ฉันกินได้ไหมคะ'];
  if(compact.indexOf('วีแกน')>=0&&eatingQuestion)return ['ฉันกินวีแกน','我吃纯素，这道菜我可以吃吗？','ฉันกินวีแกน อาหารจานนี้ฉันกินได้ไหมคะ'];
  if(/อาหารจานนี้.*เจ|จานนี้.*อาหารเจ/.test(compact))return dict.find(function(x){return x[0]==='จานนี้เป็นอาหารเจไหม'});
  if(/มี.*อาหารเจ|มี.*เมนูเจ/.test(compact))return dict.find(function(x){return x[0]==='มีอาหารเจไหม'});
  if(/มี.*มังสวิรัติ/.test(compact))return dict.find(function(x){return x[0]==='มีอาหารมังสวิรัติไหม'});
  if(/มี.*วีแกน/.test(compact))return dict.find(function(x){return x[0]==='มีอาหารวีแกนไหม'});
  if(/ห้องน้ำ|ห้องสุขา|ห้องส้วม|สุขา/.test(compact))return ['ห้องน้ำ','你好，请问洗手间怎么走？','ห้องน้ำอยู่ที่ไหน?'];
  if(/ราคา|เท่าไหร่|กี่บาท/.test(compact))return ['ราคา','这个多少钱？','อันนี้ราคาเท่าไหร่?'];
  if(/โรงแรม/.test(compact))return dict.find(function(x){return x[0]==='โรงแรม'});
  if(/แท็กซี่|เรียกรถ/.test(compact))return dict.find(function(x){return x[0]==='แท็กซี่'});
  if(/เช็กอิน|เช็คอิน/.test(compact))return dict.find(function(x){return x[0]==='เช็กอิน'});
  if(/ขอบคุณ/.test(compact))return dict.find(function(x){return x[0]==='ขอบคุณ'});
  if(/ไม่เผ็ด/.test(compact))return dict.find(function(x){return x[0]==='ไม่เผ็ด'});
  if(/คิดเงิน|จ่ายเงิน/.test(compact))return dict.find(function(x){return x[0]==='คิดเงิน'});
  return dict.find(function(x){return exactOrPolite(x[0])});
 }
 if(/五辛|五荤/.test(compact)){if(/哪些|包括|什么/.test(compact))return ['ผักฉุน 5 อย่างมีอะไรบ้าง','请问五辛包括哪些？','ผักฉุน 5 อย่างมีอะไรบ้างคะ'];if(/不要放|不放|不吃|没有/.test(compact))return ['ไม่ใส่ผักฉุน 5 อย่าง','请不要放五辛。','กรุณาไม่ใส่ผักฉุน 5 อย่างค่ะ'];if(/有|含/.test(compact))return ['ผักฉุน 5 อย่างมีไหม','请问有五辛吗？','มีผักฉุน 5 อย่างไหมคะ'];return ['ผักฉุน 5 อย่าง','五辛','ผักฉุน 5 อย่าง'];}
 if((compact.indexOf('我食素')>=0||compact.indexOf('我吃素')>=0||compact.indexOf('食素')>=0||compact.indexOf('素食者')>=0)&&(/可以吃|能吃吗|能不能吃/.test(compact)))return ['เมนูนี้คนกินเจกินได้ไหม','我食素，这道菜我可以吃吗？','ฉันกินเจค่ะ จานนี้ฉันกินได้ไหมคะ'];
 if((compact.indexOf('我吃素')>=0||compact.indexOf('素食')>=0)&&compact.indexOf('可以吃')>=0)return ['จานนี้เป็นมังสวิรัติไหม','我吃素，这道菜我可以吃吗？','ฉันกินมังสวิรัติค่ะ จานนี้ฉันกินได้ไหมคะ'];
 if((compact.indexOf('我吃纯素')>=0||compact.indexOf('纯素')>=0)&&compact.indexOf('可以吃')>=0)return ['จานนี้เป็นวีแกนไหม','我吃纯素，这道菜我可以吃吗？','ฉันกินวีแกนค่ะ จานนี้ฉันกินได้ไหมคะ'];
 return dict.find(function(x){return exactOrPolite(x[1])});
}
function addHistory(cn,th){translationHistory.unshift({cn:cn,th:th,time:new Date().toLocaleTimeString('th-TH',{hour:'2-digit',minute:'2-digit'})});if(translationHistory.length>200)translationHistory.length=200;try{localStorage.setItem('history',JSON.stringify(translationHistory))}catch(e){translationHistory=translationHistory.slice(0,50);try{localStorage.setItem('history',JSON.stringify(translationHistory))}catch(ignore){}}}function saveToHistory(m,result){var cn=m.source==='th'?result:m.text,th=m.source==='th'?m.text:result;addHistory(cn,th)}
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
function renderChat(){
 var box=document.getElementById('chatMessages');if(!box)return;
 box.innerHTML=chatLog.map(function(m){
   var result=m.status==='pending'?'กำลังแปล…':(m.error||m.result||'');
   return '<article class="chatMessage"><small class="chatSource" dir="auto">'+escapeHTML(m.text)+'</small><div class="translatedText">'+escapeHTML(result)+'</div></article>';
 }).join('');
 var latest=box.lastElementChild;
 if(latest)box.scrollTop+=latest.getBoundingClientRect().top-box.getBoundingClientRect().top-2;
}
function saveChat(i){var m=chatLog[i];if(!m||!m.result)return;var cn=m.source==='th'?m.result:m.text,th=m.source==='th'?m.text:m.result;save(th,cn)}
function escapeHTML(s){return String(s||'').replace(/[&<>"]/g,function(x){return {'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;'}[x]})}
function speakEncoded(s){App.speak(decodeURIComponent(s))}
function saveEncoded(th,cn){save(decodeURIComponent(th),decodeURIComponent(cn))}
window.lastSpoken='';
window.onSpeechResult=function(s){var b=document.getElementById('micButton');if(b)b.classList.remove('recording');var status=document.getElementById('listenStatus');if(status){status.textContent=s?'ได้ยินแล้ว กำลังแปลเสียง…':'ไม่ได้ยินเสียงพูด ลองอีกครั้ง';status.classList.toggle('active',!!s)}if(s)sendText(s)};
window.onSpeechError=function(message){var b=document.getElementById('micButton'),status=document.getElementById('listenStatus');if(b)b.classList.remove('recording');if(status){status.textContent=message;status.classList.add('active')}};
window.onListeningStatus=function(message){var status=document.getElementById('listenStatus');if(status)status.textContent=message};
window.onTranslationResult=function(out,error,requestId){if(requestId&&requestId===ocrRequestId){var raw=ocrText;ocrText='';ocrRequestId='';if(error){dialog('<h2>อ่านข้อความแล้ว</h2><div class="card">'+escapeHTML(raw)+'</div><p>'+escapeHTML(error)+'</p>');return}showOcrTranslation(raw,out);return}if(!pendingMessage||pendingMessage.requestId!==requestId)return;var m=pendingMessage;if(m.timer)clearTimeout(m.timer);m.status=error?'error':'done';m.error=error||'';m.result=out||'';pendingMessage=null;renderChat();if(!error)saveToHistory(m,m.result);var s=document.getElementById('listenStatus');if(s){s.textContent=error?'แปลไม่สำเร็จ: '+error:'แปลเรียบร้อย';s.classList.remove('active')}};
function showTranslation(cn,th){addHistory(cn,th);dialog('<h2>คำแปล</h2><div class="card"><b>'+escapeHTML(th)+'</b><hr>'+escapeHTML(cn)+'</div><button class="btn" onclick="speakEncoded(\''+encodeURIComponent(cn)+'\')">🔊 ฟังเสียงจีน</button> <button class="btn" onclick="saveEncoded(\''+encodeURIComponent(th)+'\',\''+encodeURIComponent(cn)+'\')">♡ บันทึก</button>')}
function save(th,cn){th=String(th||'').trim();cn=String(cn||'').trim();if(!th||!cn)return;saved=readList('saved');var exists=saved.some(function(x){return String(x.th||x.t||'').trim()===th&&String(x.cn||'').trim()===cn});if(!exists){saved.unshift({th:th,cn:cn,time:new Date().toLocaleTimeString('th-TH',{hour:'2-digit',minute:'2-digit'})});try{localStorage.setItem('saved',JSON.stringify(saved))}catch(e){toast('พื้นที่บันทึกรายการโปรดเต็ม')}}toast('บันทึกประโยคแล้ว • '+saved.length+' รายการ')}
function showPhraseList(){var s='<h2>ประโยคเที่ยว</h2>';dict.forEach(function(x){s+='<div class="card"><b>'+x[2]+'</b><p>'+x[1]+'</p><button class="btn" onclick="App.speak(\''+x[1]+'\')">ฟังเสียง</button> <button class="btn" onclick="save(\''+x[2]+'\',\''+x[1]+'\')">บันทึก</button></div>'});dialog(s)}
function searchPhrases(){dialog('<h2>ค้นหาประโยค</h2><input class="field" id="q" placeholder="เช่น ห้องน้ำ ราคา โรงแรม"><button class="btn" onclick="runSearch()">ค้นหา</button><div id="results"></div>')}function runSearch(){var q=document.getElementById('q').value,arr=dict.filter(function(x){return x.join(' ').indexOf(q)>=0}),s='';arr.forEach(function(x){s+='<div class="card">'+x[2]+'<br>'+x[1]+' <button class="btn" onclick="App.speak(\''+x[1]+'\')">🔊</button><button class="btn" onclick="save(\''+x[2]+'\',\''+x[1]+'\')">♡</button></div>'});document.getElementById('results').innerHTML=s||'ไม่พบประโยค'}
function showHistory(){dialog('<h2>ประวัติและรายการโปรด</h2><div class="archiveTabs"><button id="historyTab" class="btn archiveTab" onclick="showHistoryItems()">ประวัติ</button><button id="savedTab" class="btn archiveTab" onclick="showSavedItems()">รายการโปรด</button></div><div id="archiveStatus" class="archiveStatus"></div><div id="items" class="archiveList"></div>');renderItems('history')}function showHistoryItems(){renderItems('history')}function showSavedItems(){renderItems('saved')}function speakArchiveItem(i){var x=currentArchiveItems[i];if(x&&x.cn)App.speak(x.cn)}function renderItems(kind){var box=document.getElementById('items');if(!box)return;var isSaved=kind==='saved',items=isSaved?readList('saved'):translationHistory;currentArchiveItems=items;var ht=document.getElementById('historyTab'),st=document.getElementById('savedTab'),status=document.getElementById('archiveStatus');if(ht)ht.classList.toggle('active',!isSaved);if(st)st.classList.toggle('active',isSaved);if(status)status.textContent=(isSaved?'รายการโปรด ':'ประวัติ ')+items.length+' รายการ';box.innerHTML=items.map(function(x,i){return'<article class="card archiveItem"><div class="archiveThai">'+escapeHTML(x.th||x.t||'')+'</div><div class="archiveChinese">'+escapeHTML(x.cn||'')+'</div><div class="archiveActions"><button class="btn" onclick="speakArchiveItem('+i+')">🔊 ฟังเสียง</button></div></article>'}).join('')||'<p class="archiveEmpty">ยังไม่มีรายการ</p>';box.scrollTop=0}function editPlaces(){var s='<h2>บันทึกสถานที่</h2>';Object.keys(places).forEach(function(k){s+='<label>'+k+'</label><input class="field" id="p-'+k+'" placeholder="กรอกที่อยู่" value="'+(places[k]||'')+'">' });s+='<button class="btn" onclick="savePlaces()">บันทึก</button>';dialog(s)}function savePlaces(){Object.keys(places).forEach(function(k){places[k]=document.getElementById('p-'+k).value});localStorage.places=JSON.stringify(places);closeDialog();toast('บันทึกสถานที่แล้ว')}function sharePlace(k){if(!places[k]){editPlaces();return}App.share(k+': '+places[k])}
function chooseImage(){if(window.App)App.selectImage()}
window.onCameraPreview=function(data){if(page!==2)return;var img=document.getElementById('cameraPreview');img.src=data;img.parentNode.classList.add('shown');document.getElementById('cameraStatus').textContent='รับภาพแล้ว กำลังอ่านข้อความจีน…';document.getElementById('cameraResult').textContent=''};
window.onCameraError=function(message){if(page===2)document.getElementById('cameraStatus').textContent=message};
function readPhoto(i){if(i.files&&i.files[0]){var r=new FileReader();r.onload=function(){window.onCameraPreview(r.result)};r.readAsDataURL(i.files[0])}}
window.onOcrResult=function(text){if(page!==2)return;if(!text){window.onCameraError('รับภาพแล้ว แต่ไม่พบข้อความจีนที่อ่านได้');return}ocrText=text;ocrRequestId='ocr-'+Date.now()+'-'+Math.random().toString(36).slice(2);document.getElementById('cameraStatus').textContent='อ่านข้อความแล้ว กำลังแปล…';document.getElementById('cameraResult').textContent=text;App.translate(text,'zh',ocrRequestId)};
function showOcrTranslation(raw,translated){if(page!==2)return;document.getElementById('cameraStatus').textContent='แปลเรียบร้อย';document.getElementById('cameraResult').textContent='ข้อความจีน\n'+raw+'\n\nคำแปลไทย\n'+translated}
window.onLiveCaption=function(text){if(page===2)document.getElementById('cameraStatus').textContent=text};
function latestChat(){for(var i=chatLog.length-1;i>=0;i--)if(chatLog[i].result)return chatLog[i];return null}
function copyLatest(){var m=latestChat();if(!m)return;if(window.App&&typeof App.copyText==='function'){App.copyText(m.result);toast('คัดลอกคำแปลแล้ว');return}var f=document.createElement('textarea');f.value=m.result;f.className='tempCopy';document.body.appendChild(f);f.select();try{document.execCommand('copy')}finally{f.remove()}toast('คัดลอกคำแปลแล้ว')}
function speakLatest(){var m=latestChat();if(m&&window.App)App.speak(m.source==='th'?m.result:m.text)}
function favoriteLatest(){var m=latestChat();if(m)saveChat(chatLog.indexOf(m))}
window.modelStatus=function(s){toast(s)};
function toast(s){var d=document.createElement('div');d.className='themeToast';d.textContent=s;d.style.cssText='position:absolute;z-index:20;bottom:5%;left:10%;width:80%;text-align:center;background:white;color:#8a3b5c;border-radius:20px;padding:12px;box-shadow:0 3px 15px #aaa';document.getElementById('stage').appendChild(d);setTimeout(function(){d.remove()},1800)}go(0);
