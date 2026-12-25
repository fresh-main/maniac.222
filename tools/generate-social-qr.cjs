// Generate the bitmap font images used by the social links in chat.
// QR version 4, error correction L, byte mode, mask 0.
const fs = require('fs');
const zlib = require('zlib');
const root = 'src/main/resources/assets/maniac';
const links = {
  tg: ['https://t.me/leonfreshmain', '\ue001'],
  mc_inside: ['https://minecraft-inside.ru/user/Fresh__main', '\ue002'],
  youtube: ['https://www.youtube.com/@Freshmain_oficial', '\ue003'],
};
function mul(x, y) {
  let z = 0;
  for (let i = 7; i >= 0; i--) {
    z = (z << 1) ^ ((z >>> 7) * 0x11d);
    z ^= ((y >>> i) & 1) * x;
  }
  return z;
}
function ecc(data, degree) {
  const divisor = Array(degree).fill(0);
  divisor[degree - 1] = 1;
  let root = 1;
  for (let i = 0; i < degree; i++) {
    for (let j = 0; j < degree; j++) {
      divisor[j] = mul(divisor[j], root);
      if (j + 1 < degree) divisor[j] ^= divisor[j + 1];
    }
    root = mul(root, 2);
  }
  const rem = Array(degree).fill(0);
  for (const byte of data) {
    const factor = byte ^ rem.shift();
    rem.push(0);
    for (let i = 0; i < degree; i++) rem[i] ^= mul(divisor[i], factor);
  }
  return rem;
}
function matrix(url) {
  const bytes = Buffer.from(url, 'utf8');
  if (bytes.length > 78) throw Error('URL too long for QR version 4-L');
  const bits = [];
  function append(v, n) { for (let i = n - 1; i >= 0; i--) bits.push((v >>> i) & 1); }
  append(4, 4); append(bytes.length, 8);
  for (const b of bytes) append(b, 8);
  append(0, Math.min(4, 640 - bits.length));
  while (bits.length % 8) bits.push(0);
  const data = [];
  for (let i = 0; i < bits.length; i += 8) data.push(bits.slice(i, i + 8).reduce((a, b) => a * 2 + b, 0));
  for (let pad = 0; data.length < 80; pad++) data.push(pad % 2 ? 0x11 : 0xec);
  const stream = [...data, ...ecc(data, 20)];
  const n = 33, m = Array.from({length:n}, () => Array(n).fill(false));
  const fixed = Array.from({length:n}, () => Array(n).fill(false));
  function set(x,y,v) { if (x >= 0 && y >= 0 && x < n && y < n) { m[y][x] = !!v; fixed[y][x] = true; } }
  for (let i = 0; i < n; i++) { set(6,i,i%2===0); set(i,6,i%2===0); }
  for (const [cx,cy] of [[3,3],[n-4,3],[3,n-4]])
    for (let dy=-4;dy<=4;dy++) for(let dx=-4;dx<=4;dx++) {
      const d=Math.max(Math.abs(dx),Math.abs(dy)); set(cx+dx,cy+dy,d!==2 && d!==4);
    }
  for(let dy=-2;dy<=2;dy++) for(let dx=-2;dx<=2;dx++) set(26+dx,26+dy,Math.max(Math.abs(dx),Math.abs(dy))!==1);
  const format = 0x77c4;
  const bit = i => (format >>> i) & 1;
  for(let i=0;i<6;i++) set(8,i,bit(i));
  set(8,7,bit(6)); set(8,8,bit(7)); set(7,8,bit(8));
  for(let i=9;i<15;i++) set(14-i,8,bit(i));
  for(let i=0;i<8;i++) set(n-1-i,8,bit(i));
  for(let i=8;i<15;i++) set(8,n-15+i,bit(i));
  set(8,n-8,true);
  let k=0;
  for(let right=n-1;right>=1;right-=2) {
    if(right===6) right=5;
    for(let v=0;v<n;v++) for(let j=0;j<2;j++) {
      const x=right-j, y=((right+1)&2)===0 ? n-1-v : v;
      if(fixed[y][x]) continue;
      const b=k<stream.length*8 ? ((stream[k>>>3] >>> (7-(k&7)))&1) : 0;
      m[y][x]=!!(b ^ ((x+y)%2===0 ? 1 : 0)); k++;
    }
  }
  return m;
}
function crc(buf) {
  let c=0xffffffff;
  for(const b of buf) { c ^= b; for(let i=0;i<8;i++) c=(c>>>1)^((c&1)?0xedb88320:0); }
  return (c^0xffffffff)>>>0;
}
function chunk(type, data) {
  const t=Buffer.from(type), len=Buffer.alloc(4), sum=Buffer.alloc(4);
  len.writeUInt32BE(data.length); sum.writeUInt32BE(crc(Buffer.concat([t,data])));
  return Buffer.concat([len,t,data,sum]);
}
function png(m) {
  const size=82, raw=Buffer.alloc((size*4+1)*size);
  for(let y=0;y<size;y++) for(let x=0;x<size;x++) {
    const mx=(x>>>1)-4, my=(y>>>1)-4;
    const black=mx>=0 && my>=0 && mx<33 && my<33 && m[my][mx];
    const p=y*(size*4+1)+1+x*4;
    raw[p]=raw[p+1]=raw[p+2]=black?0:255; raw[p+3]=255;
  }
  const hdr=Buffer.alloc(13); hdr.writeUInt32BE(size,0); hdr.writeUInt32BE(size,4); hdr[8]=8; hdr[9]=6;
  return Buffer.concat([Buffer.from([137,80,78,71,13,10,26,10]),chunk('IHDR',hdr),chunk('IDAT',zlib.deflateSync(raw)),chunk('IEND',Buffer.alloc(0))]);
}
fs.mkdirSync(root+'/textures/font',{recursive:true}); fs.mkdirSync(root+'/font',{recursive:true});
const providers=[];
for(const [name,[url,char]] of Object.entries(links)) {
  fs.writeFileSync(root+'/textures/font/qr_'+name+'.png',png(matrix(url)));
  providers.push({type:'bitmap',file:'maniac:font/qr_'+name+'.png',height:82,ascent:8,chars:[char]});
}
fs.writeFileSync(root+'/font/social_qr.json',JSON.stringify({providers},null,2)+'\n');
