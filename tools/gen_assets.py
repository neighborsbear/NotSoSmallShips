"""언어, 모델, 조합법, 도트 그림을 만든다. 실행: python3 tools/gen_assets.py"""
import json, os
from PIL import Image
R='src/main/resources/'; A=R+'assets/shipwright/'; D=R+'data/shipwright/'
def w(p,o):
    os.makedirs(os.path.dirname(p),exist_ok=True); json.dump(o,open(p,'w',encoding='utf-8'),ensure_ascii=False,indent=2)
def png(p,rows,pal):
    im=Image.new('RGBA',(16,16)); 
    assert len(rows)==16,(p,len(rows))
    for y,r in enumerate(rows):
        assert len(r)==16,(p,y,len(r))
        for x,c in enumerate(r):
            if c!='.': im.putpixel((x,y),pal[c])
    os.makedirs(os.path.dirname(p),exist_ok=True); im.save(p)
h=lambda s:tuple(int(s[i:i+2],16) for i in (0,2,4))+(255,)
WOODS={'oak':('b8945f','9f7f4f','6b5230','참나무','Oak'),'spruce':('82613a','6b4f2e','46331c','가문비나무','Spruce'),'birch':('d7c185','c3ad72','8f7d4e','자작나무','Birch'),
'jungle':('b88764','a07252','6e4c35','정글나무','Jungle'),'acacia':('ba6337','a2522b','6f351a','아카시아나무','Acacia'),'dark_oak':('5a3b1d','462d14','2a1a0b','짙은 참나무','Dark Oak'),
'cherry':('e7c2b4','d9a99a','a8766c','벚나무','Cherry'),'mangrove':('7e3a35','692d2a','431a19','맹그로브나무','Mangrove'),'bamboo':('dcc562','c3aa4c','87742f','대나무','Bamboo'),
'crimson':('7e3a56','6a2f48','43192c','진홍빛','Crimson'),'warped':('398382','2c6b69','174544','뒤틀린','Warped')}
LINE=["........k.......","....k...k.......","...www.www..k...","...www.www.ww...","...www.www.ww...","....k...k...k...","..wwww.wwww.ww..","..wwww.wwww.ww..",
"..wwww.wwww.ww..","....k...k...k..k","dd..k...k...k.kk","aadddddddddddddd","aabkbbkbbkbbkbb.",".aabbbbbbbbbbb..","..ccccccccccc...","................"]
TREA=["......k..k......","..k..ww.ww..k...",".ww..ww.ww.ww...",".ww..ww.ww.ww...","..k...k..k..k...",".www.ww.ww.www..",".www.ww.ww.www..",".www.ww.ww.www..",
"..k...k..k..k..k","dd..............","aaddk.k..k..k.dd","aaaddddddddddddd","aabkbkbkbkbkbkbb","aabbbbbbbbbbbbb.",".cccccccccccccc.","..cccccccccccc.."]
for wood,(a,b,c,_,_) in WOODS.items():
    pal={'a':h(a),'b':h(b),'c':h(c),'d':h(a),'k':h('2b1d10'),'w':h('efe9dc')}
    for n,art in (('ship_of_the_line',LINE),('treasure_ship',TREA)):
        png(A+f'textures/item/{wood}_{n}.png',art,pal)
        w(A+f'models/item/{wood}_{n}.json',{'parent':'item/generated','textures':{'layer0':f'shipwright:item/{wood}_{n}'}})
png(A+'textures/item/mallet.png',["................",".......kkk......","......kaabk.....",".....kaabbbk....","....kaabbbbck...",".....kbbbbcck...","......kbbccck...",".......kcckk....","......kskk......",".....ksk........","....ksk.........","...ksk..........","..ksk...........",".ksk............",".kk.............","................"],
 {'k':h('3a2612'),'a':h('d2ad75'),'b':h('b08a55'),'c':h('7f5f38'),'s':h('8a6a3f')})
def bow(a,b,c,e): return {'k':h('1f2226'),'a':h(a),'b':h(b),'c':h(c),'e':h(e)}
BOW=["................","............kk..","..........kkaak.","........kkaabbk.","......kkaabbbbk.","....kkaabbbebk..","..kkaabbbbbbbk..",".kaabbbbbebbk...",".kccbbbbbbbbk...","..kkccbbebbk....","....kkccbbbk....","......kkcck.....","........kk......","................","................","................"]
png(A+'textures/item/icebreaker_bow.png',BOW,bow('e8e8e8','b8bcc0','7c8187','5c6066'))
png(A+'textures/item/reinforced_icebreaker_bow.png',BOW,bow('8ff0e4','4a4f58','2f333a','49c9bb'))
for i in ('mallet',): w(A+f'models/item/{i}.json',{'parent':'item/handheld','textures':{'layer0':f'shipwright:item/{i}'}})
for i in ('icebreaker_bow','reinforced_icebreaker_bow'): w(A+f'models/item/{i}.json',{'parent':'item/generated','textures':{'layer0':f'shipwright:item/{i}'}})
# 건조대: 작업대 다리 위에 판자, 그 위에 작은 배 골조
def el(f,t,tex,**k): return {'from':f,'to':t,'faces':{d:{'texture':tex} for d in ('north','south','east','west','up','down')}}
els=[el([0,11,0],[16,13,16],'#planks')]+[el([x,0,z],[x+3,11,z+3],'#log') for x in (1,12) for z in (1,12)]+[el([2,4,2],[14,5,14],'#planks'),
 el([7,13,1],[9,14,15],'#log')]+[el([4,14,z],[12,15,z+1],'#log') for z in (3,7,11)]+[el([x,14,z],[x+1,16,z+1],'#log') for x in (3,12) for z in (3,7,11)]
w(A+'models/block/berth.json',{'parent':'block/block','textures':{'planks':'minecraft:block/spruce_planks','log':'minecraft:block/stripped_oak_log','particle':'minecraft:block/spruce_planks'},'elements':els})
w(A+'blockstates/berth.json',{'variants':{f'facing={d}':{'model':'shipwright:block/berth','y':y} for d,y in (('north',0),('east',90),('south',180),('west',270))}})
w(A+'models/item/berth.json',{'parent':'shipwright:block/berth'})
ko={'itemGroup.shipwright':'Not So Small Ships','item.shipwright.made_of':'재질: %s','block.shipwright.berth':'건조대','item.shipwright.mallet':'조선공의 나무망치','item.shipwright.icebreaker_bow':'쇄빙 선수','item.shipwright.reinforced_icebreaker_bow':'강화 쇄빙 선수',
'item.shipwright.icebreaker_bow.tooltip':'멈춘 배에 우클릭해 달면 얼음을 깨며 나아갑니다','item.shipwright.reinforced_icebreaker_bow.tooltip':'꽁꽁 언 얼음과 푸른얼음까지 깨며 나아갑니다',
'entity.shipwright.ship_of_the_line':'전열함','entity.shipwright.treasure_ship':'보물선',
'stage.shipwright.keel':'용골 놓기','stage.shipwright.frame':'늑골 세우기','stage.shipwright.planking':'외판 붙이기','stage.shipwright.deck':'갑판 깔기','stage.shipwright.mast':'돛대 세우기','stage.shipwright.rigging':'돛 달기',
'message.shipwright.wood_unknown':'아직 구해 본 적 없는 나무입니다','message.shipwright.no_water':'이 배가 들어갈 넓고 깊은 물이 근처에 없습니다','message.shipwright.delivered':'%s %s/%s',
'message.shipwright.need_materials':'재료가 더 필요합니다: %s','message.shipwright.ready':'배가 완성됐습니다. 나무망치로 받침을 쳐서 진수하세요','message.shipwright.stage_done':'%s 완료. 다음은 %s입니다','message.shipwright.progress':'%s %s%%',
'message.shipwright.launch_blocked':'물 위에 진수할 자리가 없습니다. 주변을 비워 주세요','message.shipwright.bow_already':'이미 달려 있습니다','message.shipwright.bow_moving':'배를 멈춘 뒤에 달 수 있습니다','message.shipwright.bow_installed':'%s 장착 완료',
'message.shipwright.ice_protected':'이곳의 얼음은 깰 수 없습니다',
'gui.shipwright.wood':'나무: %s','gui.shipwright.start':'건조 시작','gui.shipwright.cancel':'건조 그만두기','gui.shipwright.cancel_confirm':'지은 부분은 절반만 돌려받음','gui.shipwright.stats':'길이 %s블록 · 좌석 %s · 짐칸 %s · 대포 %s',
'gui.shipwright.done':'완료','gui.shipwright.launching':'진수 중','gui.shipwright.ready':'완성! 나무망치로 진수하세요','gui.shipwright.working':'%s %s%%'}
en={'itemGroup.shipwright':'Not So Small Ships','item.shipwright.made_of':'Made of %s','block.shipwright.berth':"Shipwright's Berth",'item.shipwright.mallet':"Shipwright's Mallet",'item.shipwright.icebreaker_bow':'Icebreaker Bow','item.shipwright.reinforced_icebreaker_bow':'Reinforced Icebreaker Bow',
'item.shipwright.icebreaker_bow.tooltip':'Right-click a resting ship to fit it. Breaks ice as she sails','item.shipwright.reinforced_icebreaker_bow.tooltip':'Also breaks packed ice and blue ice',
'entity.shipwright.ship_of_the_line':'Ship of the Line','entity.shipwright.treasure_ship':'Treasure Ship',
'stage.shipwright.keel':'Lay keel','stage.shipwright.frame':'Raise frames','stage.shipwright.planking':'Plank hull','stage.shipwright.deck':'Lay decks','stage.shipwright.mast':'Step masts','stage.shipwright.rigging':'Rig sails',
'message.shipwright.wood_unknown':'You have not found this wood yet','message.shipwright.no_water':'No water nearby is wide and deep enough for this ship','message.shipwright.delivered':'%s %s/%s',
'message.shipwright.need_materials':'More materials needed: %s','message.shipwright.ready':'The ship is finished. Strike the berth with the mallet to launch her','message.shipwright.stage_done':'%s done. Next: %s','message.shipwright.progress':'%s %s%%',
'message.shipwright.launch_blocked':'There is no free water to launch into. Clear the area','message.shipwright.bow_already':'Already fitted','message.shipwright.bow_moving':'The ship has to lie still','message.shipwright.bow_installed':'%s fitted',
'message.shipwright.ice_protected':'The ice here may not be broken',
'gui.shipwright.wood':'Wood: %s','gui.shipwright.start':'Start building','gui.shipwright.cancel':'Abandon ship','gui.shipwright.cancel_confirm':'Only half of built parts returned','gui.shipwright.stats':'%s blocks · %s seats · %s slots · %s guns',
'gui.shipwright.done':'Done','gui.shipwright.launching':'Launching','gui.shipwright.ready':'Finished! Launch her with the mallet','gui.shipwright.working':'%s %s%%'}
assert ko.keys()==en.keys()
for wood,v in WOODS.items():
    for n,k,e in (('ship_of_the_line','전열함','Ship of the Line'),('treasure_ship','보물선','Treasure Ship')):
        ko[f'item.shipwright.{wood}_{n}']=f'{v[3]} {k}'; en[f'item.shipwright.{wood}_{n}']=f'{v[4]} {e}'
w(A+'lang/ko_kr.json',ko); w(A+'lang/en_us.json',en)
w(D+'loot_table/blocks/berth.json',{'type':'minecraft:block','pools':[{'rolls':1,'entries':[{'type':'minecraft:item','name':'shipwright:berth'}],'conditions':[{'condition':'minecraft:survives_explosion'}]}]})
w(R+'data/minecraft/tags/block/mineable/axe.json',{'values':['shipwright:berth']})
w(D+'tags/block/icebreaker_tier_1.json',{'values':['minecraft:ice','minecraft:frosted_ice','minecraft:snow']})
w(D+'tags/block/icebreaker_tier_2.json',{'values':['#shipwright:icebreaker_tier_1','minecraft:packed_ice','minecraft:blue_ice','minecraft:snow_block','minecraft:powder_snow']})
def shaped(n,p,k,r): w(D+f'recipe/{n}.json',{'type':'minecraft:crafting_shaped','category':'misc','pattern':p,'key':k,'result':{'id':r,'count':1}})
T=lambda t:{'tag':t}; I=lambda i:{'item':i}
shaped('berth',['LPL','PIP','L L'],{'L':T('minecraft:logs'),'P':T('minecraft:planks'),'I':I('minecraft:iron_ingot')},'shipwright:berth')
shaped('mallet',[' LL',' SL','S  '],{'L':T('minecraft:logs'),'S':I('minecraft:stick')},'shipwright:mallet')
shaped('icebreaker_bow',['  B',' BI','BII'],{'B':I('minecraft:iron_block'),'I':I('minecraft:iron_ingot')},'shipwright:icebreaker_bow')
shaped('reinforced_icebreaker_bow',['DOD','OBO','DOD'],{'D':I('minecraft:diamond'),'O':I('minecraft:obsidian'),'B':I('shipwright:icebreaker_bow')},'shipwright:reinforced_icebreaker_bow')
P=lambda n:{'tag':'minecraft:planks','count':n}; J=lambda i,n:{'item':'minecraft:'+i,'count':n}
w(D+'dockyard_recipes/ship_of_the_line.json',{'build_time':12000,'ingredients':[P(640),J('white_wool',160),J('string',96),J('iron_ingot',48)]})
w(D+'dockyard_recipes/treasure_ship.json',{'build_time':24000,'ingredients':[P(1536),J('white_wool',384),J('string',192),J('iron_ingot',128)]})
w(R+'pack.mcmeta',{'pack':{'description':'Not So Small Ships','pack_format':34}})
