package com.wawahk.chinatravel;
import androidx.test.core.app.ActivityScenario;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public class FastConversationTest {
 @Test public void quickWholePhrasesWorkOfflineAndDoNotReplacePartialMatches() throws Exception {
  try(ActivityScenario<MainActivity> a=ActivityScenario.launch(MainActivity.class)){
   long deadline=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(30);
   while(!DirectRouteTest.eval(a,"typeof sendText").contains("function")){
    if(System.nanoTime()>deadline)fail("conversation unavailable"); Thread.sleep(100);
   }
   String[][] examples={{"th","ห้องน้ำอยู่ที่ไหนคะ","请问，洗手间在哪里？"},{"th","อันนี้ราคาเท่าไหร่","这个多少钱？"},{"th","ฉันไม่กินผักฉุน 5 อย่าง","我不吃五辛。"},{"th","รับบัตรเครดิตไหมคะ","请问，可以刷信用卡吗？"},{"zh","厕所怎么走？","สุขาไปทางไหน"},{"zh","我食素。","ฉันกินเจ"},{"zh","可以刷信用卡吗？","รับบัตรเครดิตไหม"}};
   double max=0;
   for(String[] e:examples){
    String v=DirectRouteTest.eval(a,"(()=>{go(1);const start=performance.now();window.onSpeechResult("+JSONObject.quote(e[1])+","+JSONObject.quote(e[0])+");const m=chatLog[chatLog.length-1];return [m.status,m.result,performance.now()-start]})()");
    JSONArray result=new JSONArray(v);
    assertEquals("done",result.getString(0));assertEquals(e[2],result.getString(1));
    max=Math.max(max,result.getDouble(2));
   }
   assertTrue("Slow UI result "+max,max<350);
   assertEquals("true",DirectRouteTest.eval(a,"instantConversationResult('th','ห้องน้ำอยู่ที่ไหนคะ แล้วทางออกอยู่ข้างซ้ายไหม')===''"));
   assertEquals("true",DirectRouteTest.eval(a,"instantConversationResult('th','ไม่ได้กินไข่แต่ดื่มนมได้')===''"));
   android.util.Log.i("ChinaTravelQA","CHINA_TRAVEL_FAST_CONVERSATION=PASS max_visible_ms="+max);
  }
 }
}
