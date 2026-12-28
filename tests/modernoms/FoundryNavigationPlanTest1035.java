package projekt.substratum.modernoms;
public class FoundryNavigationPlanTest1035{
 public static void main(String[] args){
  int count=0;
  for(int dp=240;dp<=1000;dp++)for(float density:new float[]{1f,1.5f,2f,2.625f,3f,4f})for(float scale:new float[]{.8f,1f,1.2f,1.21f,1.5f,2f}){
   int px=Math.round(dp*density),columns=FoundryNavigationPlan.columns(px,density,scale);
   if(columns!=3&&columns!=6||6%columns!=0||px/density/columns<48f||columns==6&&scale>1.2f||columns==6&&px/density<360f)throw new AssertionError(dp+"/"+density+"/"+scale);
   count++;
  }
  if(FoundryNavigationPlan.columns(0,1,1)!=3||FoundryNavigationPlan.columns(480,0,1)!=3||FoundryNavigationPlan.columns(360,1,1)!=6)throw new AssertionError("boundary");
  System.out.println("PASS "+(count+3)+" responsive six-destination sizing cases");
 }
}
