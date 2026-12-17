// CI check: Java 1.14.4 status ping to ViaProxy (ChromiumBedrock plugin) for Bedrock servers, the way the game routes them.
const net = require("net");
function varint(n){const b=[];do{let x=n&127;n>>>=7;if(n)x|=128;b.push(x)}while(n);return Buffer.from(b)}
function str(s){const b=Buffer.from(s);return Buffer.concat([varint(b.length),b])}
function readVar(buf,o){let n=0,s=0,b;do{if(o>=buf.length)return null;b=buf[o++];n|=(b&127)<<s;s+=7}while(b&128);return [n,o]}
function login(handshakeHost){return new Promise((res,rej)=>{
  const c=net.connect(25577,"127.0.0.1",()=>{
    const port=Buffer.alloc(2);port.writeUInt16BE(25577);
    const hs=Buffer.concat([varint(0),varint(498),str(handshakeHost),port,varint(2)]);
    const ls=Buffer.concat([varint(0),str("ChromiumTest")]);
    c.write(Buffer.concat([varint(hs.length),hs,varint(ls.length),ls]));
  });
  const seen=[];const t=setTimeout(()=>{c.destroy();res(seen.length?seen:["no answer in 25s"])},25000);
  let acc=Buffer.alloc(0);
  c.on("data",d=>{acc=Buffer.concat([acc,d]);for(;;){const l=readVar(acc,0);if(!l)return;const [len,o]=l;if(acc.length<o+len)return;
    const pkt=acc.slice(o,o+len);acc=acc.slice(o+len);const [id,p]=readVar(pkt,0);
    if(id===0){const [sl,q]=readVar(pkt,p);seen.push("disconnect: "+pkt.slice(q,q+sl).toString().slice(0,300));clearTimeout(t);c.destroy();res(seen);return}
    seen.push("login packet id "+id+" ("+len+" bytes)"); if(id===2){seen.push("LOGIN SUCCESS");}}});
  c.on("error",e=>{clearTimeout(t);res(seen.concat(["socket "+e.message]))});
})}
function ping(handshakeHost){return new Promise((res,rej)=>{
  const c=net.connect(25577,"127.0.0.1",()=>{
    const port=Buffer.alloc(2);port.writeUInt16BE(25577);
    const hs=Buffer.concat([varint(0),varint(498),str(handshakeHost),port,varint(1)]);
    c.write(Buffer.concat([varint(hs.length),hs]));c.write(Buffer.from([1,0]));
  });
  let acc=Buffer.alloc(0);const t=setTimeout(()=>{c.destroy();rej(new Error("timeout"))},20000);
  c.on("data",d=>{acc=Buffer.concat([acc,d]);const l=readVar(acc,0);if(!l)return;const [len,o]=l;if(acc.length<o+len)return;
    const pkt=acc.slice(o,o+len);const [id,p]=readVar(pkt,0);clearTimeout(t);c.destroy();
    if(id===0){const [sl,q]=readVar(pkt,p);res(JSON.parse(pkt.slice(q,q+sl).toString()))}else{const [sl,q]=readVar(pkt,p);res({disconnect:pkt.slice(q,q+sl).toString()})}});
  c.on("error",e=>{clearTimeout(t);rej(e)});
})}
(async()=>{
  let ok=0;
  for (const h of ["p-19132.donutsmp.net.cc.127-0-0-1.sslip.io","p-19132.play.galaxite.net.cc.127-0-0-1.sslip.io","p-19132.mco.cubecraft.net.cc.127-0-0-1.sslip.io"]) {
    try { const r=await ping(h); console.log(h, "=>", JSON.stringify(r).slice(0,300)); if(r.description||r.players) ok++; } catch(e){ console.log(h, "FAILED", e.message); }
  }
  console.log("Bedrock pings OK:", ok);
  for (const h of ["p-19132.donutsmp.net.cc.127-0-0-1.sslip.io","p-19132.play.galaxite.net.cc.127-0-0-1.sslip.io"]) console.log("JOIN (no account)", h, "=>", JSON.stringify(await login(h)));
  process.exit(ok>0?0:1);
})();
