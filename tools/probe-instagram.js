const {chromium}=require('playwright');(async()=>{const b=await chromium.launch({proxy:process.env.HTTPS_PROXY?{server:process.env.HTTPS_PROXY}:undefined});
const c=await b.newContext({ignoreHTTPSErrors:false,userAgent:'Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0.0.0 Mobile Safari/537.36',viewport:{width:400,height:860},isMobile:true,hasTouch:true});
const p=await c.newPage();const h={};p.on('request',r=>{const u=new URL(r.url());const k=r.method()+' '+u.host+(u.host.includes('cdn')?'':u.pathname);h[k]=(h[k]||0)+1});
p.on('websocket',w=>console.log('WS',w.url().split('?')[0]));
for(const u of ['https://www.instagram.com/accounts/login/','https://www.instagram.com/instagram/']){try{const r=await p.goto(u,{timeout:45000});console.log(r.status(),p.url());await p.waitForTimeout(9000);await p.mouse.wheel(0,1500);await p.waitForTimeout(3000);await p.screenshot({path:'ig_'+u.split('/')[3]+'.png'});}catch(e){console.log('ERR',u,e.message.slice(0,200))}}
console.log(JSON.stringify(h,null,1));await b.close()})()
