// CI: full Bedrock join as the game routes it, with a real Bedrock account (CHROMIUM_TEST_REFRESH in ViaProxy).
const net = require("net");
const host = process.argv[2] || "test-19132.donutsmp.net.cc.127-0-0-1.sslip.io";
function varint(n){const b=[];do{let x=n&127;n>>>=7;if(n)x|=128;b.push(x)}while(n);return Buffer.from(b)}
function str(s){const b=Buffer.from(s);return Buffer.concat([varint(b.length),b])}
function readVar(buf,o){let n=0,s=0,b;do{if(o>=buf.length)return null;b=buf[o++];n|=(b&127)<<s;s+=7}while(b&128);return [n,o]}
const c=net.connect(25577,"127.0.0.1",()=>{
  const port=Buffer.alloc(2);port.writeUInt16BE(25577);
  const hs=Buffer.concat([varint(0),varint(498),str(host),port,varint(2)]);
  const ls=Buffer.concat([varint(0),str("ChromiumTest")]);
  c.write(Buffer.concat([varint(hs.length),hs,varint(ls.length),ls]));
});
let acc=Buffer.alloc(0),compressed=false,loggedIn=false,frames=0,result="no answer";
const zlib=require("zlib");
c.on("data",d=>{acc=Buffer.concat([acc,d]);for(;;){const l=readVar(acc,0);if(!l)return;const [len,o]=l;if(acc.length<o+len)return;
  let pkt=acc.slice(o,o+len);acc=acc.slice(o+len);
  if(compressed){const [dl,p]=readVar(pkt,0);pkt=dl?zlib.inflateSync(pkt.slice(p)):pkt.slice(p)}
  const [id,p]=readVar(pkt,0);
  if(!loggedIn){
    if(id===0){const [sl,q]=readVar(pkt,p);result="KICKED at login: "+pkt.slice(q,q+sl).toString();done();return}
    if(id===3){compressed=true;continue}
    if(id===2){loggedIn=true;console.log("LOGIN SUCCESS:",pkt.slice(p).toString("latin1").replace(/[^\x20-\x7e]/g,""));continue}
    console.log("login packet",id);continue}
  frames++;
  if(id===0x1A){const [sl,q]=readVar(pkt,p);result="KICKED in game after "+frames+" packets: "+pkt.slice(q,q+sl).toString();done();return}
  if(id===0x25&&frames<5)console.log("JOIN GAME packet received (in the world)");
  if(id===0x20){ // keep alive: answer it so the server keeps us
    const k=pkt.slice(p,p+8);const out=Buffer.concat([varint(0x0F),k]);const body=Buffer.concat([varint(0),out]);c.write(Buffer.concat([varint(body.length),body]));}
}});
c.on("close",()=>done());c.on("error",e=>{result="socket "+e.message;done()});
setTimeout(()=>{result=loggedIn?("STILL IN GAME after 45s, "+frames+" packets"):result;done()},45000);
let fin=false;function done(){if(fin)return;fin=true;console.log("RESULT:",result,"| logged in:",loggedIn,"| play packets:",frames);c.destroy();process.exit(loggedIn&&frames>20?0:1)}
