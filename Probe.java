package io.desklink;
public class Probe{
 public static void main(String[] args){
  Link[] link=new Link[1];
  link[0]=new Link(()->{
    link[0].send("move",21,-8);
    link[0].send("play",0,0);
    link[0].send("forward",0,0);
    link[0].send("right",0,0);
    link[0].stop(true);
  },()->System.exit(2));
  link[0].start("127.0.0.1",Integer.parseInt(args[0]),"ab".repeat(32));
 }
}
