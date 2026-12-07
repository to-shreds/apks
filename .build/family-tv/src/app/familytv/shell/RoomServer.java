package app.familytv.shell;

import android.content.res.AssetManager;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.*;

/** A bounded, local-only HTTP service. No arbitrary file access or privileged remote actions. */
final class RoomServer {
 private static final int MAX_BODY=32768, MAX_PLAYERS=8;
 private final AssetManager assets;private final boolean party;private final String hostToken=token(),roomToken=token();
 private final Map<String,Player> players=new HashMap<>();
 
 private final ThreadPoolExecutor pool=new ThreadPoolExecutor(4,8,15,TimeUnit.SECONDS,new ArrayBlockingQueue<Runnable>(32));
 private volatile boolean running; private ServerSocket server; private JSONObject state=new JSONObject();private int capacity=8;
 private static final class Player {final String id=token(),token=token(),name;int lastRound=-1,choice=-1;Player(String n){name=n;}}
 RoomServer(AssetManager a,boolean p){assets=a;party=p;}
 private static String token(){byte[] b=new byte[24];new SecureRandom().nextBytes(b);StringBuilder s=new StringBuilder();for(byte v:b)s.append(String.format(Locale.US,"%02x",v&255));return s.toString();}
 int port(){return party?19481:19482;}
 String hostUrl(){return "http://127.0.0.1:"+port()+"/"+(party?"party":"science")+".html#"+hostToken;}
 void start() throws IOException {
  server=new ServerSocket();server.setReuseAddress(true);
  server.bind(new InetSocketAddress(party?InetAddress.getByName("0.0.0.0"):InetAddress.getByName("127.0.0.1"),port()));running=true;
  Thread t=new Thread(()->{while(running){try{final Socket s=server.accept();try{pool.execute(()->handle(s));}catch(RejectedExecutionException e){s.close();}}catch(IOException e){if(!running)return;}}},"family-tv-room");t.setDaemon(true);t.start();
 }
 void close(){running=false;try{if(server!=null)server.close();}catch(IOException ignored){}pool.shutdownNow();synchronized(this){players.clear();state=new JSONObject();}}
 private static String line(InputStream in,int limit)throws IOException{ByteArrayOutputStream b=new ByteArrayOutputStream();for(int i=0;i<limit;i++){int c=in.read();if(c<0)throw new EOFException();if(c=='\n'){byte[] data=b.toByteArray();int len=data.length;if(len>0&&data[len-1]=='\r')len--;return new String(data,0,len,StandardCharsets.US_ASCII);}b.write(c);}throw new IOException("Header too long");}
 private static byte[] read(InputStream in,int max)throws IOException{ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] temp=new byte[4096];int n;while((n=in.read(temp))!=-1){if(b.size()+n>max)throw new IOException("Too large");b.write(temp,0,n);}return b.toByteArray();}
 private static byte[] exact(InputStream in,int length)throws IOException{byte[] data=new byte[length];int p=0;while(p<length){int n=in.read(data,p,length-p);if(n<0)throw new EOFException();p+=n;}return data;}
 private static void response(OutputStream out,int status,String mime,byte[] data)throws IOException{
  String reason=status==200?"OK":status==400?"Bad Request":status==401?"Unauthorized":status==404?"Not Found":status==409?"Conflict":"Error";
  String h="HTTP/1.1 "+status+" "+reason+"\r\nContent-Type: "+mime+"\r\nContent-Length: "+data.length+"\r\nCache-Control: no-store\r\nConnection: close\r\nX-Content-Type-Options: nosniff\r\nReferrer-Policy: no-referrer\r\nContent-Security-Policy: default-src 'self'; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline'; connect-src 'self'; img-src 'self' data:; frame-ancestors 'none'; object-src 'none'; base-uri 'none'\r\n\r\n";
  out.write(h.getBytes(StandardCharsets.US_ASCII));out.write(data);out.flush();
 }
 private static void json(OutputStream out,int status,JSONObject value)throws IOException{response(out,status,"application/json; charset=utf-8",value.toString().getBytes(StandardCharsets.UTF_8));}
 private void handle(Socket socket){
  try(Socket s=socket){
   s.setSoTimeout(4000);InputStream in=new BufferedInputStream(s.getInputStream());OutputStream out=s.getOutputStream();String[] request=line(in,2048).split(" ");if(request.length!=3||!("GET".equals(request[0])||"POST".equals(request[0])))return;
   String path=request[1];boolean post="POST".equals(request[0]),local=s.getInetAddress().isLoopbackAddress();Map<String,String> headers=new HashMap<>();for(int i=0;i<40;i++){String h=line(in,2048);if(h.isEmpty())break;if(i==39)return;int split=h.indexOf(':');if(split<=0)return;String k=h.substring(0,split).toLowerCase(Locale.US);if(headers.containsKey(k))return;headers.put(k,h.substring(split+1).trim());}
   if(headers.containsKey("transfer-encoding"))return;
   int len=Integer.parseInt(headers.containsKey("content-length")?headers.get("content-length"):"0");if(len<0||len>MAX_BODY||(!post&&len!=0))return;
   byte[] data=exact(in,len);
   if(path.startsWith("/api/")){if(!party){json(out,404,new JSONObject());return;}String auth=headers.get("authorization");String credential=auth!=null&&auth.startsWith("Bearer ")?auth.substring(7):"";JSONObject body=post?new JSONObject(new String(data,StandardCharsets.UTF_8)):new JSONObject();handleApi(out,path,post,local,credential,body);return;}
   if(post){json(out,404,new JSONObject());return;}
   String file=path.startsWith("/")?path.substring(1):"";boolean allowed=local&&Arrays.asList(party?"party.html":"science.html","shared.css","shared.js","models.js",party?"party.js":"science.js","qrcode.min.js").contains(file);
   if(party&&Arrays.asList("phone.html","phone.js","shared.css").contains(file))allowed=true;
   if(!allowed){json(out,404,new JSONObject());return;}
   try(InputStream f=assets.open(file)){String mime=file.endsWith(".html")?"text/html; charset=utf-8":file.endsWith(".css")?"text/css; charset=utf-8":"application/javascript; charset=utf-8";response(out,200,mime,read(f,1024*1024));}
  }catch(Exception ignored){}
 }
 private synchronized void handleApi(OutputStream out,String path,boolean post,boolean local,String auth,JSONObject body)throws Exception{
  if(("/api/info".equals(path)||"/api/host".equals(path)||"/api/reserve-local".equals(path)||"/api/kick".equals(path))){
   if(!local||!hostToken.equals(auth)){json(out,401,new JSONObject());return;}
   if("/api/info".equals(path)&&!post){String ip=lanAddress();json(out,200,new JSONObject().put("url",ip.isEmpty()?"":"http://"+ip+":"+port()+"/phone.html#"+roomToken));return;}
   if("/api/host".equals(path)&&!post){JSONArray a=new JSONArray();for(Player p:players.values())a.put(new JSONObject().put("id",p.id).put("name",p.name).put("round",p.lastRound).put("choice",p.choice));json(out,200,new JSONObject().put("players",a));return;}
   if("/api/reserve-local".equals(path)&&post){if(players.size()>=capacity){json(out,409,new JSONObject());return;}capacity--;json(out,200,new JSONObject().put("ok",true));return;}
   if("/api/kick".equals(path)&&post){String id=body.optString("id","");players.values().removeIf(p->p.id.equals(id));json(out,200,new JSONObject().put("ok",true));return;}
   if("/api/host".equals(path)&&post){JSONObject next=body.optJSONObject("state");if(next==null){json(out,400,new JSONObject());return;}state=next;capacity=Math.max(0,Math.min(MAX_PLAYERS,body.optInt("capacity",MAX_PLAYERS)));json(out,200,new JSONObject().put("ok",true));return;}
   json(out,404,new JSONObject());return;
  }
  if("/api/join".equals(path)&&post){
   if(!roomToken.equals(auth)){json(out,401,new JSONObject());return;}String name=body.optString("name","").trim();if(name.isEmpty()||name.length()>20){json(out,400,new JSONObject());return;}if(players.size()>=capacity){json(out,409,new JSONObject());return;}
   Player p=new Player(name);players.put(p.token,p);json(out,200,new JSONObject().put("id",p.id).put("token",p.token).put("name",p.name));return;
  }
  Player p=players.get(auth);if(p==null){json(out,401,new JSONObject());return;}
  if("/api/state".equals(path)&&!post){json(out,200,state);return;}
  if("/api/leave".equals(path)&&post){players.remove(auth);json(out,200,new JSONObject().put("ok",true));return;}
  if("/api/answer".equals(path)&&post){int round=body.optInt("round",-1),choice=body.optInt("choice",-1);JSONArray choices=state.optJSONArray("choices");if(!"answer".equals(state.optString("phase"))||round!=state.optInt("round",-2)||round<=p.lastRound||choice<0||choices==null||choice>=choices.length() ){json(out,409,new JSONObject());return;}p.lastRound=round;p.choice=choice;json(out,200,new JSONObject().put("ok",true));return;}
  json(out,404,new JSONObject());
 }
 private static String lanAddress(){try{String fallback="";Enumeration<NetworkInterface> interfaces=NetworkInterface.getNetworkInterfaces();while(interfaces.hasMoreElements()){NetworkInterface n=interfaces.nextElement();if(!n.isUp()||n.isLoopback())continue;Enumeration<InetAddress> addresses=n.getInetAddresses();while(addresses.hasMoreElements()){InetAddress a=addresses.nextElement();if(a instanceof Inet4Address&&a.isSiteLocalAddress()){if(n.getName().startsWith("wlan")||n.getName().startsWith("eth"))return a.getHostAddress();if(fallback.isEmpty())fallback=a.getHostAddress();}}}return fallback;}catch(Exception e){return "";}}
}
