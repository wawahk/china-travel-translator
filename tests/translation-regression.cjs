const {test}=require('node:test'),assert=require('node:assert/strict'),vm=require('node:vm'),fs=require('node:fs'),path=require('node:path');
const root=process.argv[2]||path.resolve(__dirname,'..','app/src/main/assets/www');
const src=fs.readFileSync(path.join(root,'app.js'),'utf8');
const runtime=src.slice(0,src.lastIndexOf('go(0)'));
const valid=[
 ['ฉันกินเจ','th','我食素。'],
 ['มีอาหารเจไหมคะ','th','有斋菜吗？'],
 ['เมนูอาหารเจ','th','素食菜单'],
 ['ฉันกินวีแกนแบบกินนมกับไข่','th','我吃蛋奶素，可以吃鸡蛋和奶制品。'],
 ['ฉันกินมังสวิรัติแบบกินไข่และนมได้ค่ะ','th','我吃蛋奶素，可以吃鸡蛋和奶制品。'],
 ['ฉันกินวีแกนค่ะ','th','我吃纯素。'],
 ['ฉันไม่ได้กินเจ','th','我不食素。'],
 ['ฉันกินเจ แต่ไม่กินหอมและกระเทียม','th','我食素，但不吃葱和大蒜。'],
 ['จานนี้มีไข่หรือนมไหมคะ','th','这道菜含鸡蛋或奶吗？'],
 ['ไม่มีเมนูวีแกน','th','没有纯素菜单。'],
 ['มีเมนูวีแกนไหม','th','有纯素菜单吗？'],
 ['จานนี้มีผักฉุน 5 อย่าง','th','这道菜含五辛。'],
 ['จานนี้ไม่มีผักฉุน 5 อย่าง','th','这道菜不含五辛。'],
 ['ห้องน้ำปิดแล้ว อย่าเข้า','th','洗手间已经关了，请不要进去。'],
 ['ห้องน้ำ','th','洗手间'],['โรงแรม','th','酒店'],['ราคา','th','价格'],
 ['ไม่เผ็ด','th','不辣'],['ขอไม่เผ็ด','th','不要辣'],
 ['ขอบคุณนะคะ','th','谢谢'],['อันนี้ราคาเท่าไหร่?','th','这个多少钱？'],
 ['这道菜含五辛。','zh','จานนี้มีผักฉุน 5 อย่าง'],
 ['这道菜不含五辛。','zh','จานนี้ไม่มีผักฉุน 5 อย่าง'],
 ['这道菜含五辛吗？','zh','จานนี้มีผักฉุน 5 อย่างไหม'],
 ['没有纯素菜单。','zh','ไม่มีเมนูวีแกน'],
 ['我吃蛋奶素，可以吃鸡蛋和奶制品。','zh','ฉันกินมังสวิรัติแบบกินไข่และนมได้'],
 ['我吃素。','zh','ฉันกินมังสวิรัติค่ะ'],
];
const forward=[
 ['ฉันกินเจไม่กินผัดฉุน 5 อย่าง','th'],['ดิฉันทานอาหารเจ ไม่ทานผักฉุนทั้งห้าชนิดค่ะ','th'],
 ['ราคาไม่เกิน 100 บาท','th'],['ราคา 108.50 บาท รวมภาษีแล้วหรือยัง','th'],
 ['โรงแรมนี้เต็มแล้ว คืนนี้ไม่ต้องไป','th'],['แท็กซี่ไม่ได้จอดที่โรงแรม อยู่ตรงสถานี','th'],
 ['ขอบคุณ แต่วันนี้ยังไม่จ่ายเงินค่ะ','th'],['อย่าใส่น้ำปลา แต่ใส่ไข่ได้ค่ะ','th'],
 ['หาอาหารวีแกนไม่ได้เลย ฉันจะไปซื้อผลไม้','th'],['ฉันกินวีแกนไหม','th'],
 ['ฉันกินวีแกนแบบกินนมกับไข่ แต่ไม่กินถั่ว','th'],
 ['จานนี้มีไข่หรือนมไหม แล้วราคาเท่าไหร่คะ','th'],
 ['ฉันไม่กินเจ ฉันกินมังสวิรัติ แต่กินไข่ได้','th'],['แพ้ถั่ว ขอไม่ใส่ถั่วและน้ำมันถั่ว','th'],
 ['อาหารนี้ใส่ผักฉุน 5 อย่าง แต่มื้อหน้าขอไม่ใส่','th'],
 ['这道菜不含五辛，但含牛奶和鸡蛋。','zh'],['谢谢，但我不去酒店。','zh'],
 ['这个不是五十元，是十五元。','zh'],['菜单上写着不含五辛，不含奶，也不含鸡蛋。','zh'],
 ['这里不能打车，请走到东门。','zh'],['请把左边那个拿来，我不要右边那个。','zh'],
];
function setup(){
 const nodes=new Map(),history=new Map(),calls=[];
 const c={window:{},setTimeout:()=>1,clearTimeout(){},requestAnimationFrame:f=>f(),history,
 localStorage:{getItem:k=>history.get(k)||null,setItem:(k,v)=>history.set(k,v)},
 document:{getElementById:id=>{if(!nodes.has(id))nodes.set(id,{blur(){},classList:{add(){},remove(){},toggle(){}},textContent:'',innerHTML:'',value:'',setAttribute(){},getBoundingClientRect:()=>({top:0})});return nodes.get(id)}},
 App:{translate:(...a)=>calls.push(a),hideKeyboard(){}},calls};
 c.window.App=c.App;vm.createContext(c);vm.runInContext(runtime,c);return c;
}
test('typed and untagged speech use the general engine with whole original input',()=>{
 for(const [source,lang] of [...valid,...forward]){
  const c=setup();
  c.document.getElementById('messageInput').value=source;
  c.sendTyped();
  assert.equal(c.calls.length,1);
  assert.deepEqual(c.calls[0].slice(0,2),[source,lang]);
  c.window.onSpeechResult(source);
  assert.equal(c.calls.length,2);
  assert.deepEqual(c.calls[1].slice(0,2),[source,lang]);
 }
});
test('OCR uses the same complete native translation route',()=>{
 const c=setup();c.page=2;c.window.onOcrResult('菜单上写着不含牛奶和鸡蛋，但含芝麻。');
 assert.deepEqual(c.calls[0].slice(0,2),['菜单上写着不含牛奶和鸡蛋，但含芝麻。','zh']);
});

test('final speech fast path requires an exact whole sentence; rest stays on the general engine',()=>{
 const c=setup();
 for(const [source,lang,translation] of [
  ['ห้องน้ำอยู่ที่ไหนคะ','th','请问，洗手间在哪里？'],
  ['ฉันไม่กินผักฉุน 5 อย่าง','th','我不吃五辛。'],
  ['可以刷信用卡吗？','zh','รับบัตรเครดิตไหม']]){
   c.window.onSpeechResult(source,lang);
   assert.equal(c.calls.length,0);
   const msg=c.chatLog.at(-1);
   assert.equal(msg.text,source);
   assert.equal(msg.status,'done');
   assert.equal(msg.result,translation);
 }
 for(const [source,lang] of [['ห้องน้ำอยู่ที่ไหนคะ แล้วขอทางไปสถานีด้วย','th'],['我食素，但可以吃鸡蛋。','zh'],...forward]){
  const before=c.calls.length;
  c.window.onSpeechResult(source,lang);
  assert.equal(c.calls.length,before+1);
  assert.deepEqual(c.calls.at(-1).slice(0,2),[source,lang]);
 }
});
