from PIL import Image, ImageDraw, ImageFont
import sys
B='C:/Windows/Fonts/malgunbd.ttf'; R='C:/Windows/Fonts/malgun.ttf'
BG=(23,62,72); FG=(255,255,255); SUB=(190,220,225); GOLD=(184,134,11)
def rr(im,r):
    m=Image.new('L',im.size,0); ImageDraw.Draw(m).rounded_rectangle((0,0,*im.size),r,fill=255); im.putalpha(m); return im
shots=[('chara_detail','캐릭터별 굿즈를 한눈에','보유·미보유·구매예정을 탭 하나로 정리'),
       ('chara','최애 수집 현황','선호 캐릭터 순서대로 진행률 확인'),
       ('my','나의 컬렉션 통계','캐릭터 비율과 보유 수를 자동 집계'),
       ('search_q','공식 굿즈 검색','시리즈·캐릭터·카테고리로 빠르게 찾기'),
       ('pending','구매 예정 관리','배송 상태와 구매일을 기록하고 알림 받기')]
for i,(f,t,s) in enumerate(shots,1):
    c=Image.new('RGB',(1080,1920),BG); d=ImageDraw.Draw(c)
    d.text((540,150),t,font=ImageFont.truetype(B,84),fill=FG,anchor='mm')
    d.text((540,255),s,font=ImageFont.truetype(R,44),fill=SUB,anchor='mm')
    im=Image.open(f+'.png').convert('RGB').crop((0,80,1080,2340))
    h=1540; w=round(1080*h/2260); im=rr(im.resize((w,h),Image.LANCZOS),36)
    x=(1080-w)//2; y=340
    d.rounded_rectangle((x-6,y-6,x+w+6,y+h+6),42,fill=(10,35,42))
    c.paste(im,(x,y),im); c.save(f'shot_{i}.png')
# feature graphic
icon=Image.open('C:/Users/hadow/AndroidStudioProjects/WuwaGoods/docs/play/play_store_icon_512.png').convert('RGBA').resize((300,300),Image.LANCZOS)
g=Image.new('RGB',(1024,500),BG); d=ImageDraw.Draw(g)
g.paste(rr(icon,66),(90,100),rr(icon.copy(),66))
d.text((450,190),'wuwa goods',font=ImageFont.truetype(B,88),fill=FG,anchor='lm')
d.text((454,285),'굿즈 수집 기록장',font=ImageFont.truetype(B,48),fill=(230,190,90),anchor='lm')
d.text((456,355),'비공식 팬 제작 앱',font=ImageFont.truetype(R,32),fill=SUB,anchor='lm')
g.save('feature.png')
s=Image.new('RGB',(1500,540),(0,0,0)); [s.paste(Image.open(f'shot_{i}.png').resize((300,533)),((i-1)*300,0)) for i in range(1,6)]; s.save('preview.png')
