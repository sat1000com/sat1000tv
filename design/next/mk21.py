from playwright.sync_api import sync_playwright
from PIL import Image
im=Image.open('/mnt/user-data/uploads/39cdb63a-image.jpg').convert('RGB'); print(im.size)
im.crop((0,0,1200,826)).save('p_top.png'); im.crop((0,1040,1200,1330)).save('p_mid.png'); im.crop((0,1757,1200,1920)).save('p_bot.png')
CSS='''@font-face{font-family:R;src:url(readex_medium.ttf);font-weight:500}@font-face{font-family:R;src:url(readex_bold.ttf);font-weight:700}*{box-sizing:border-box;margin:0}body{width:1200px;font-family:R;font-weight:500;color:#1c1214;background:#faf7f1}
.cap{height:140px;padding:20px 40px;background:#fff;border-bottom:4px solid #d0a043;display:flex;align-items:center;gap:26px}.cap>b{width:88px;height:88px;border-radius:50%;background:#7e1020;color:#f3cf7e;font-size:46px;display:grid;place-items:center;flex:none}.cap h1{font-size:40px}.cap p{font-size:28px;color:#756a69}
img{display:block}.k{margin:0 28px;background:#fff;border-left:3px solid #ece4dc;border-right:3px solid #ece4dc;padding:10px 30px 24px}.t{font-size:38px;font-weight:700;margin-bottom:18px}
.sg{display:flex;background:#f6ede6;border-radius:30px;padding:9px;gap:9px}.sg div{flex:1;height:92px;border-radius:24px;display:flex;align-items:center;justify-content:center;gap:18px;font-size:33px;font-weight:700;color:#6d5f5a}.sg .on{background:#7e1020;color:#fff;box-shadow:0 5px 14px #7e102055}.sg i{font-style:normal;min-width:62px;height:58px;padding:0 13px;border-radius:17px;background:#fff;color:#7e1020;display:grid;place-items:center;font-size:29px}
.in{height:122px;border-radius:30px;border:5px solid #7e1020;display:flex;align-items:center;padding:0 32px;font-size:42px;font-weight:700;margin-top:18px}.in span{flex:1}.in u{text-decoration:none;background:#f6ede6;color:#7e1020;border-radius:20px;padding:10px 20px;font-size:34px}
.h{font-size:29px;color:#756a69;margin-top:16px}.pv{margin-top:20px;background:#fbf3e2;border:3px solid #e2bd63;border-radius:24px;padding:18px 28px;font-size:30px;display:flex;justify-content:space-between;align-items:center}.pv b{color:#7a0c1a;font-size:38px}'''
sg=lambda a,on:f'<div class="sg"><div class="{"on" if on==0 else ""}"><i>{a[1]}</i>{a[0]}</div><div class="{"on" if on==1 else ""}"><i>$</i>دولار</div></div>'
A=f'<div class="k"><div class="t">السعر</div>{sg(("ليرة سورية","ل.س"),0)}<div class="in"><span>150,000,000</span><u>ل.س</u></div><div class="pv"><span>يظهر للمشتري</span><b>150,000,000 ل.س</b></div></div>'
B=f'<div class="k"><div class="t">السعر</div>{sg(("ليرة سورية","ل.س"),1)}<div class="in"><span>20,000</span><u>$</u></div><div class="pv"><span>يظهر للمشتري</span><b>20,000 $</b></div></div>'
J=[('sier-1','1','عملة البلد','تظهر وحدها حسب المحافظة: ل.س في سوريا، ₺ في تركيا',A),('sier-2','2','الدولار بديل','بضغطة واحدة يتحول السعر إلى الدولار',B)]
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--no-sandbox','--disable-background-networking']); g=b.new_page(viewport={'width':1200,'height':900})
    for n,k,t,d,x in J:
        open(n+'.html','w').write(f'<html dir="rtl"><meta charset="utf-8"><style>{CSS}</style><div class="cap"><b>{k}</b><div><h1>{t}</h1><p>{d}</p></div></div><img src="p_top.png">{x}<img src="p_mid.png"><img src="p_bot.png"></html>'); g.goto(f'file:///tmp/mk/{n}.html'); g.wait_for_timeout(400); g.screenshot(path=n+'.png',full_page=True)
a=[Image.open(j[0]+'.png') for j in J]; W=Image.new('RGB',(2420,a[0].height),'white'); [W.paste(i,(k*1220,0)) for k,i in enumerate(a)]; W.resize((1210,a[0].height//2)).save('all21.jpg'); print('done')
