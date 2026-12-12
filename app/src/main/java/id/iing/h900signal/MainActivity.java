package id.iing.h900signal;
import android.app.*;
import android.os.*;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import android.text.InputType;
import org.json.*;
import java.net.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
 final int green=0xff6be0cb; final Handler h=new Handler(); ScheduledExecutorService worker;
 volatile String sid="",host="192.168.0.63",user="admin",pass=""; volatile int generation;
 TextView status,signal,details; Graph graph; final ArrayList<Integer> samples=new ArrayList<>();
 TextView label(LinearLayout l,String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(green);t.setPadding(0,12,0,12);l.addView(t);return t;}
 public void onCreate(Bundle b){super.onCreate(b);host=getPreferences(0).getString("host",host);user=getPreferences(0).getString("user",user);
 ScrollView sc=new ScrollView(this);LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(32,32,32,32);l.setBackgroundColor(0xff080e0e);sc.addView(l);setContentView(sc);
 label(l,"IING-STD H900 SIGNAL Mamae",24);status=label(l,"Masukkan login H900",16);signal=label(l,"— dBm",48);graph=new Graph();l.addView(graph,new LinearLayout.LayoutParams(-1,220));details=label(l,"Belum ada data",18);Button settings=new Button(this);settings.setText("Pengaturan / Login");l.addView(settings);settings.setOnClickListener(v->settings());label(l,"Developed by IING-STD with Mamae",13);}
 void settings(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);EditText ip=new EditText(this),u=new EditText(this),p=new EditText(this);ip.setHint("IP H900");ip.setText(host);u.setHint("Username");u.setText(user);p.setHint("Password admin");p.setInputType(129);l.addView(ip);l.addView(u);l.addView(p);new AlertDialog.Builder(this).setTitle("Login H900").setView(l).setNegativeButton("Batal",null).setPositiveButton("Simpan",(d,w)->{String a=ip.getText().toString().trim();if(!a.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}")){status.setText("IP tidak valid");return;}stop();host=a;user=u.getText().toString();pass=p.getText().toString();sid="";samples.clear();graph.invalidate();getPreferences(0).edit().putString("host",host).putString("user",user).apply();start();}).show();}
 protected void onStart(){super.onStart();start();}protected void onStop(){stop();super.onStop();}
 void stop(){generation++;if(worker!=null){worker.shutdownNow();worker=null;}}
 void start(){if(worker!=null||pass.isEmpty())return;int g=++generation;worker=Executors.newSingleThreadScheduledExecutor();worker.scheduleWithFixedDelay(()->poll(g),0,5,TimeUnit.SECONDS);}
 JSONObject rpc(String token,String obj,String method,JSONObject args)throws Exception{HttpURLConnection c=(HttpURLConnection)new URL("http://"+host+"/ubus").openConnection();try{c.setConnectTimeout(4000);c.setReadTimeout(4000);c.setInstanceFollowRedirects(false);c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");JSONObject q=new JSONObject().put("jsonrpc","2.0").put("id",1).put("method","call").put("params",new JSONArray().put(token).put(obj).put(method).put(args));try(OutputStream o=c.getOutputStream()){o.write(q.toString().getBytes("UTF-8"));}ByteArrayOutputStream b=new ByteArrayOutputStream();try(InputStream in=c.getInputStream()){byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1){b.write(buf,0,n);if(b.size()>1000000)throw new IOException();}}JSONArray r=new JSONObject(b.toString("UTF-8")).getJSONArray("result");if(r.getInt(0)!=0)throw new IOException("RPC "+r.getInt(0));return r.getJSONObject(1);}finally{c.disconnect();}}
 void poll(int g){try{if(g!=generation)return;if(sid.isEmpty())sid=rpc("00000000000000000000000000000000","session","login",new JSONObject().put("username",user).put("password",pass)).getString("ubus_rpc_session");JSONObject j=rpc(sid,"iwinfo","info",new JSONObject().put("device","wlan0"));int s=j.getInt("signal");if(s>=0||s< -120)throw new IOException();int n=j.optInt("noise",0);JSONObject net=rpc(sid,"network.interface","dump",new JSONObject());boolean up=false;JSONArray arr=net.optJSONArray("interface");if(arr!=null)for(int i=0;i<arr.length();i++){JSONObject x=arr.getJSONObject(i);if("wwan".equals(x.optString("interface")))up=x.optBoolean("up");}final boolean connected=up;h.post(()->{if(g!=generation)return;status.setText((connected?"WWAN terhubung":"WWAN terputus")+" • "+host);signal.setText(s+" dBm");samples.add(s);if(samples.size()>120)samples.remove(0);graph.invalidate();details.setText("SSID: "+j.optString("ssid","—")+"\nBSSID: "+j.optString("bssid","—")+"\nChannel: "+j.optString("channel","—")+"\nNoise: "+(n<0?n+" dBm":"—")+"\nSNR: "+(n<0?(s-n)+" dB":"—")+"\nLink rate: "+(j.has("bitrate")?j.optDouble("bitrate")/1000+" Mbps":"—")+"\nMin / Max: "+Collections.min(samples)+" / "+Collections.max(samples)+" dBm");});}catch(Exception e){sid="";h.post(()->{if(g!=generation)return;status.setText("Gagal membaca H900 • cek IP, Wi-Fi ZTE dan login");signal.setText("— dBm");details.setText("Data tidak tersedia");});}}
 class Graph extends View{Paint p=new Paint(3);Graph(){super(MainActivity.this);}protected void onDraw(Canvas c){super.onDraw(c);p.setColor(0xff203838);for(int i=0;i<5;i++){float y=i*getHeight()/4f;c.drawLine(0,y,getWidth(),y,p);}p.setColor(green);p.setStrokeWidth(3);for(int i=1;i<samples.size();i++){float x1=(i-1)*getWidth()/119f,x2=i*getWidth()/119f;float y1=(-samples.get(i-1)-20)*getHeight()/100f,y2=(-samples.get(i)-20)*getHeight()/100f;c.drawLine(x1,y1,x2,y2,p);}}}
}