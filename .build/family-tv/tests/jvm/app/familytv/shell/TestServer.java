package app.familytv.shell;
import android.content.res.AssetManager;
public final class TestServer {public static void main(String[] args)throws Exception{RoomServer server=new RoomServer(new AssetManager(args[0]),"party".equals(args[1]));server.start();try{System.out.println(server.hostUrl());System.out.flush();System.in.read();}finally{server.close();}}}
