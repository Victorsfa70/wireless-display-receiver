package lt.tvcast.displayreceiver;
import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.net.wifi.p2p.WifiP2pDevice;
import android.net.wifi.p2p.WifiP2pInfo;
import android.net.wifi.p2p.WifiP2pManager;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.Collection;

public class DiagnosticActivity extends Activity {
 private WifiP2pManager manager;
 private WifiP2pManager.Channel channel;
 private TextView output;
 private Button groupButton, stopButton;
 private final Handler handler = new Handler();
 private boolean groupCreated;
 private int groupPollCount;
 private final Runnable groupPoll = new Runnable() {
  @Override public void run() {
   if(!groupCreated || channel==null)return;
   groupPollCount++;
   manager.requestGroupInfo(channel,g->{
    if(g==null)log("Verificação "+groupPollCount+"/10: requestGroupInfo ainda sem grupo.");
    else{log("Verificação "+groupPollCount+"/10: grupo="+g.getNetworkName()+" | dona="+g.isGroupOwner()+" | clientes="+g.getClientList().size());}
   });
   manager.requestConnectionInfo(channel,info->{
    if(info==null)log("Verificação "+groupPollCount+"/10: connectionInfo sem resposta.");
    else log("Verificação "+groupPollCount+"/10: groupFormed="+info.groupFormed+" | isGroupOwner="+info.isGroupOwner+(info.groupOwnerAddress!=null?" | IP="+info.groupOwnerAddress.getHostAddress():""));
   });
   if(groupPollCount<10)handler.postDelayed(this,2000);
   else log("Fim das verificações: aguardamos 20 segundos após createGroup.");
  }
 };
 @Override public void onCreate(Bundle state) {
  super.onCreate(state);
  LinearLayout root=new LinearLayout(this); root.setOrientation(1); root.setPadding(28,20,28,20); root.setGravity(Gravity.CENTER_HORIZONTAL); root.setBackgroundColor(0xFF101522);
  TextView title=new TextView(this); title.setText("Diagnóstico Wi-Fi Direct"); title.setTextSize(25); title.setTextColor(0xFFFFFFFF); root.addView(title);
  TextView intro=new TextView(this); intro.setText("Este teste não transmite vídeo. A criação de grupo é manual e temporária."); intro.setTextColor(0xFFDDDDDD); intro.setTextSize(15); root.addView(intro);
  Button search=button("1. Verificar e procurar dispositivos"); groupButton=button("2. Testar criação de grupo Wi-Fi Direct"); stopButton=button("Encerrar grupo / parar teste");
  root.addView(search); root.addView(groupButton); root.addView(stopButton);
  output=new TextView(this); output.setTextColor(0xFFFFFFFF); output.setTextSize(15); output.setText("Aguardando teste. Nada será alterado até tocar nos botões.");
  ScrollView scroll=new ScrollView(this); scroll.addView(output); LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,0,1); lp.topMargin=16; root.addView(scroll,lp); setContentView(root);
  manager=(WifiP2pManager)getSystemService(Context.WIFI_P2P_SERVICE);
  boolean feature=getPackageManager().hasSystemFeature(PackageManager.FEATURE_WIFI_DIRECT);
  log("FEATURE_WIFI_DIRECT: "+feature); log("WifiP2pManager: "+(manager!=null?"disponível":"AUSENTE"));
  if(!feature||manager==null) search.setEnabled(false);
  groupButton.setEnabled(false); stopButton.setEnabled(false);
  search.setOnClickListener(v->search()); groupButton.setOnClickListener(v->createGroup()); stopButton.setOnClickListener(v->stopTest());
 }
 private Button button(String s){Button b=new Button(this);b.setText(s);b.setTextSize(15);return b;}
 private void log(String s){runOnUiThread(()->output.append("\n"+s));}
 private boolean permission(){
  if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED)return true;
  requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION},41); log("Permissão de localização solicitada. Conceda e toque novamente."); return false;
 }
 private void init(){
  if(channel==null){channel=manager.initialize(this,getMainLooper(),()->{log("Canal P2P desconectado.");channel=null;});log("initialize(): "+(channel!=null?"retornou canal":"FALHOU"));}
 }
 private void search(){
  if(!permission())return; init(); if(channel==null)return; log("\n--- DESCOBERTA ---");
  manager.discoverPeers(channel,new WifiP2pManager.ActionListener(){
   public void onSuccess(){log("discoverPeers: SUCESSO (pedido aceito pelo serviço)");manager.requestPeers(channel,peers->{Collection<WifiP2pDevice> list=peers.getDeviceList();log("requestPeers: "+list.size()+" dispositivo(s)");for(WifiP2pDevice d:list)log("• "+d.deviceName+" | "+d.deviceAddress+" | status="+d.status);});groupButton.setEnabled(true);}
   public void onFailure(int reason){log("discoverPeers: FALHOU. Código="+reason+" ("+reasonName(reason)+")");}
  });
 }
 private String reasonName(int r){if(r==WifiP2pManager.BUSY)return "BUSY";if(r==WifiP2pManager.ERROR)return "ERROR";if(r==WifiP2pManager.P2P_UNSUPPORTED)return "P2P_UNSUPPORTED";return "desconhecido";}
 private void createGroup(){
  if(!permission())return;init();if(channel==null)return;log("\n--- CRIAÇÃO DE GRUPO (manual) ---");manager.stopPeerDiscovery(channel,null);
  manager.createGroup(channel,new WifiP2pManager.ActionListener(){
   public void onSuccess(){groupCreated=true;groupPollCount=0;log("createGroup: SUCESSO. Pedido aceito pelo serviço Wi-Fi Direct.");log("Aguardando formação do grupo e verificando por até 20 segundos...");stopButton.setEnabled(true);handler.postDelayed(groupPoll,1000);handler.postDelayed(()->{if(groupCreated){log("Tempo esgotado (60 s). Encerrando grupo.");stopTest();}},60000);
   }
   public void onFailure(int reason){log("createGroup: FALHOU. Código="+reason+" ("+reasonName(reason)+")");}
  });
 }
 private void stopTest(){
  handler.removeCallbacksAndMessages(null);if(channel==null){log("Nenhum canal ativo.");return;}
  manager.stopPeerDiscovery(channel,null);manager.removeGroup(channel,new WifiP2pManager.ActionListener(){
   public void onSuccess(){groupCreated=false;log("removeGroup: SUCESSO. Grupo encerrado.");stopButton.setEnabled(false);}
   public void onFailure(int reason){log("removeGroup: falhou. Código="+reason);}
  });
 }
 @Override protected void onDestroy(){
  handler.removeCallbacksAndMessages(null);
  if(channel!=null){try{manager.stopPeerDiscovery(channel,null);if(groupCreated)manager.removeGroup(channel,null);channel.close();}catch(SecurityException ignored){}channel=null;}
  super.onDestroy();
 }
}