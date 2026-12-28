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
ROW=["................","................","................","..............k.","............kks.","..........kk.s..","c.......kk..s..c","aac....k...s..aa","kaaacccccccsaaa.",".kaabbbbbbsbaak.",".kbaaaaaasaaabk.","..kbbbbbsbbbbk..","...kkccscccck...",".....kskkkk.....","....sbs.........","....bbs........."]
for wood,(a,b,c,_,_) in WOODS.items():
    pal={'a':h(a),'b':h(b),'c':h(c),'d':h(a),'k':h('2b1d10'),'w':h('efe9dc'),'s':h('8a6a3f')}
    for n,art in (('ship_of_the_line',LINE),('treasure_ship',TREA),('rowboat',ROW)):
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
png(A+'textures/item/anchor.png',["......kkk.......",".....kaabk......",".....kbkbk......","......kbk.......","...kkkkbkkkk....","..kaabbbbbbck...","...kkkkbkkkk....","......kbk.......","......kbk.......",".k....kbk....k..","kak...kbk...kak.","kbbk..kbk..kbbk.","kabbk.kbk.kbbck.",".kkabbkbkbbckk..","...kkabbbckk....",".....kkkkk......"],
 {'k':h('17191d'),'a':h('8d939c'),'b':h('5d636c'),'c':h('3e434a')})
w(A+'models/item/anchor.json',{'parent':'item/generated','textures':{'layer0':'shipwright:item/anchor'}})
# 칠한 외판: 염료 색을 곱하므로 밝은 회색으로 그린다
rows=[]
for y in range(16):
    r=y//4; line=''
    for x in range(16):
        if y%4==3: c='d'
        elif x==(3,11,7,14)[r]: c='d'
        elif y%4==0: c='a' if (x*7+r*5)%6 else 'b'
        else: c='b' if (x//3+y*3+r)%4 else 'c'
        line+=c
    rows.append(line)
png(A+'textures/block/painted_planks.png',rows,{'a':h('ffffff'),'b':h('f0f0f0'),'c':h('e0e0e0'),'d':h('b4b4b4')})
# 쇄빙 선수의 철판: 테두리에 못을 박은 두 장짜리 판
def platepx(x,y):
    if y in (0,8): return 'a'
    if y in (7,15): return 'd'
    if x==(15 if y<8 else 7): return 'd'
    if x==(0 if y<8 else 8): return 'a'
    if (y%8) in (2,5) and x%8 in (2,5) and x%16 in ((2,13) if y<8 else (5,10)): return 'e' if (y%8)==2 else 'd'
    return 'b' if (x*5+y*3)%7 else 'c'
rows=[''.join(platepx(x,y) for x in range(16)) for y in range(16)]
png(A+'textures/block/icebreaker_plate.png',rows,{'a':h('d3d7da'),'b':h('a3a8ad'),'c':h('979ca2'),'d':h('6a7077'),'e':h('eceff1')})
png(A+'textures/block/reinforced_icebreaker_plate.png',rows,{'a':h('5a616c'),'b':h('3a404a'),'c':h('343a43'),'d':h('1f242b'),'e':h('6fe6da')})
# 건조대: 작업대 다리 위에 판자, 그 위에 작은 배 골조
def el(f,t,tex,**k): return {'from':f,'to':t,'faces':{d:{'texture':tex} for d in ('north','south','east','west','up','down')}}
els=[el([0,11,0],[16,13,16],'#planks')]+[el([x,0,z],[x+3,11,z+3],'#log') for x in (1,12) for z in (1,12)]+[el([2,4,2],[14,5,14],'#planks'),
 el([7,13,1],[9,14,15],'#log')]+[el([4,14,z],[12,15,z+1],'#log') for z in (3,7,11)]+[el([x,14,z],[x+1,16,z+1],'#log') for x in (3,12) for z in (3,7,11)]
w(A+'models/block/berth.json',{'parent':'block/block','textures':{'planks':'minecraft:block/spruce_planks','log':'minecraft:block/stripped_oak_log','particle':'minecraft:block/spruce_planks'},'elements':els})
w(A+'blockstates/berth.json',{'variants':{f'facing={d}':{'model':'shipwright:block/berth','y':y} for d,y in (('north',0),('east',90),('south',180),('west',270))}})
w(A+'models/item/berth.json',{'parent':'shipwright:block/berth'})
# 양묘기: 받침 두 개 사이에 닻줄을 감은 통, 옆에 손잡이
wd=[el([2,0,2],[14,2,14],'#planks'),el([2,2,4],[4,12,12],'#log'),el([12,2,4],[14,12,12],'#log'),el([4,5,5],[12,11,11],'#log'),el([5,4,4],[11,12,12],'#iron'),
 el([0,7,7],[2,9,9],'#iron'),el([14,7,7],[16,9,9],'#iron'),el([0,3,7],[1,13,9],'#planks'),el([15,3,7],[16,13,9],'#planks')]
w(A+'models/block/windlass.json',{'parent':'block/block','textures':{'planks':'minecraft:block/spruce_planks','log':'minecraft:block/stripped_oak_log','iron':'minecraft:block/anvil','particle':'minecraft:block/spruce_planks'},'elements':wd})
w(A+'blockstates/windlass.json',{'variants':{'':{'model':'shipwright:block/windlass'}}})
ko={'itemGroup.shipwright':'Not So Small Ships','item.shipwright.made_of':'재질: %s','block.shipwright.berth':'건조대','item.shipwright.mallet':'조선공의 나무망치','item.shipwright.icebreaker_bow':'쇄빙 선수','item.shipwright.reinforced_icebreaker_bow':'강화 쇄빙 선수',
'item.shipwright.icebreaker_bow.tooltip':'멈춘 배에 우클릭해 달면 얼음을 깨며 나아갑니다','item.shipwright.reinforced_icebreaker_bow.tooltip':'꽁꽁 언 얼음과 푸른얼음까지 깨며 나아갑니다',
'entity.shipwright.build_site':'짓는 자리','entity.shipwright.deck_block':'갑판에 놓인 물건','entity.shipwright.rowboat':'노 젓는 배','block.shipwright.windlass':'양묘기','item.shipwright.anchor':'닻',
'item.shipwright.anchor.tooltip':'웅크리고 갑판에 우클릭해 답니다. 단 다음 우클릭하면 내리고 올립니다','message.shipwright.anchor_down':'닻을 내렸습니다','message.shipwright.anchor_up':'닻을 올렸습니다','message.shipwright.anchor_deep':'바닥이 너무 깊어 닻이 닿지 않습니다','message.shipwright.anchor_already':'이 배에는 이미 닻이 있습니다',
'message.shipwright.deck_full':'이 배의 갑판에는 %s개까지 놓을 수 있습니다','message.shipwright.deck_blocked':'여기에는 놓을 수 없습니다','entity.shipwright.ship_of_the_line':'전열함','entity.shipwright.treasure_ship':'보물선',
'stage.shipwright.keel':'용골 놓기','stage.shipwright.frame':'늑골 세우기','stage.shipwright.planking':'외판 붙이기','stage.shipwright.deck':'갑판 깔기','stage.shipwright.mast':'돛대 세우기','stage.shipwright.rigging':'돛 달기',
'message.shipwright.wood_unknown':'아직 구해 본 적 없는 나무입니다','message.shipwright.no_water':'이 배가 들어갈 넓고 깊은 물이 근처에 없습니다',
'message.shipwright.need_materials':'재료가 더 필요합니다: %s','message.shipwright.ready':'배가 완성됐습니다. 나무망치로 건조대를 쳐서 진수하세요','message.shipwright.stage_done':'%s 완료. 다음은 %s입니다','message.shipwright.progress':'%s %s%%',
'message.shipwright.launch_blocked':'물 위에 진수할 자리가 없습니다. 주변을 비워 주세요','message.shipwright.bow_already':'이미 달려 있습니다','message.shipwright.bow_moving':'배를 멈춘 뒤에 달 수 있습니다','message.shipwright.bow_installed':'%s 장착 완료',
'message.shipwright.ice_protected':'이곳의 얼음은 깰 수 없습니다',
'gui.shipwright.wood':'나무: %s','gui.shipwright.start':'건조 시작','gui.shipwright.cancel':'건조 그만두기','gui.shipwright.cancel_confirm':'끝낸 단계는 절반만 돌려받음','gui.shipwright.stats':'길이 %s블록 · 좌석 %s · 짐칸 %s · 대포 %s',
'gui.shipwright.done':'완료','gui.shipwright.launching':'진수 중','gui.shipwright.ready':'완성! 나무망치로 진수하세요','gui.shipwright.working':'%s %s%%'}
en={'itemGroup.shipwright':'Not So Small Ships','item.shipwright.made_of':'Made of %s','block.shipwright.berth':"Shipwright's Berth",'item.shipwright.mallet':"Shipwright's Mallet",'item.shipwright.icebreaker_bow':'Icebreaker Bow','item.shipwright.reinforced_icebreaker_bow':'Reinforced Icebreaker Bow',
'item.shipwright.icebreaker_bow.tooltip':'Right-click a resting ship to fit it. Breaks ice as she sails','item.shipwright.reinforced_icebreaker_bow.tooltip':'Also breaks packed ice and blue ice',
'entity.shipwright.build_site':'Build Site','entity.shipwright.deck_block':'Deck Block','entity.shipwright.rowboat':'Rowboat','block.shipwright.windlass':'Windlass','item.shipwright.anchor':'Anchor',
'item.shipwright.anchor.tooltip':'Sneak and right-click a deck to fit it. Then right-click to drop or weigh anchor','message.shipwright.anchor_down':'Anchor dropped','message.shipwright.anchor_up':'Anchor weighed','message.shipwright.anchor_deep':'The bottom is too deep for the anchor','message.shipwright.anchor_already':'This ship already has an anchor',
'message.shipwright.deck_full':'This deck holds %s blocks at most','message.shipwright.deck_blocked':'There is no room here','entity.shipwright.ship_of_the_line':'Ship of the Line','entity.shipwright.treasure_ship':'Treasure Ship',
'stage.shipwright.keel':'Lay keel','stage.shipwright.frame':'Raise frames','stage.shipwright.planking':'Plank hull','stage.shipwright.deck':'Lay decks','stage.shipwright.mast':'Step masts','stage.shipwright.rigging':'Rig sails',
'message.shipwright.wood_unknown':'You have not found this wood yet','message.shipwright.no_water':'No water nearby is wide and deep enough for this ship',
'message.shipwright.need_materials':'More materials needed: %s','message.shipwright.ready':'The ship is finished. Strike the berth with the mallet to launch her','message.shipwright.stage_done':'%s done. Next: %s','message.shipwright.progress':'%s %s%%',
'message.shipwright.launch_blocked':'There is no free water to launch into. Clear the area','message.shipwright.bow_already':'Already fitted','message.shipwright.bow_moving':'The ship has to lie still','message.shipwright.bow_installed':'%s fitted',
'message.shipwright.ice_protected':'The ice here may not be broken',
'gui.shipwright.wood':'Wood: %s','gui.shipwright.start':'Start building','gui.shipwright.cancel':'Abandon ship','gui.shipwright.cancel_confirm':'Finished stages return only half','gui.shipwright.stats':'%s blocks · %s seats · %s slots · %s guns',
'gui.shipwright.done':'Done','gui.shipwright.launching':'Launching','gui.shipwright.ready':'Finished! Launch her with the mallet','gui.shipwright.working':'%s %s%%'}
assert ko.keys()==en.keys()
for wood,v in WOODS.items():
    for n,k,e in (('ship_of_the_line','전열함','Ship of the Line'),('treasure_ship','보물선','Treasure Ship'),('rowboat','노 젓는 배','Rowboat')):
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
shaped('anchor',[' N ','LIL','III'],{'N':I('minecraft:chain'),'L':T('minecraft:planks'),'I':I('minecraft:iron_ingot')},'shipwright:anchor')
w(D+'tags/block/deck_decorations.json',{'values':['minecraft:lantern','minecraft:soul_lantern','#minecraft:flower_pots','#minecraft:wool_carpets','#minecraft:wool','#c:bookshelves','minecraft:hay_block','minecraft:composter','minecraft:cauldron','minecraft:target','minecraft:skeleton_skull','minecraft:pumpkin','minecraft:carved_pumpkin','minecraft:jack_o_lantern','minecraft:melon','minecraft:scaffolding','minecraft:beehive','minecraft:enchanting_table','minecraft:fletching_table']})
# 물가의 짓다 만 배
w(D+'worldgen/configured_feature/found_ship.json',{'type':'shipwright:found_ship','config':{}})
w(D+'worldgen/placed_feature/found_ship.json',{'feature':'shipwright:found_ship','placement':[{'type':'minecraft:rarity_filter','chance':90},{'type':'minecraft:in_square'},{'type':'minecraft:heightmap','heightmap':'WORLD_SURFACE_WG'},{'type':'minecraft:biome'}]})
for n in ('beach','river'): w(D+f'neoforge/biome_modifier/found_ship_{n}.json',{'type':'neoforge:add_features','biomes':f'#minecraft:is_{n}','features':'shipwright:found_ship','step':'surface_structures'})
def ent(i,lo,hi,wt): return {'type':'minecraft:item','name':'minecraft:'+i,'weight':wt,'functions':[{'function':'minecraft:set_count','count':{'type':'minecraft:uniform','min':lo,'max':hi}}]}
w(D+'loot_table/chests/found_ship.json',{'type':'minecraft:chest','pools':[{'rolls':{'type':'minecraft:uniform','min':4,'max':7},'entries':[ent('oak_planks',8,24,6),ent('oak_log',2,8,4),ent('string',2,8,4),ent('iron_nugget',3,12,4),ent('white_wool',1,6,3),ent('bread',1,4,3),ent('paper',1,5,2),ent('compass',1,1,1)]}]})
P=lambda n:{'tag':'minecraft:planks','count':n}; J=lambda i,n:{'item':'minecraft:'+i,'count':n}
w(D+'dockyard_recipes/ship_of_the_line.json',{'build_time':12000,'ingredients':[P(640),J('white_wool',160),J('string',96),J('iron_ingot',48)]})
w(D+'dockyard_recipes/treasure_ship.json',{'build_time':24000,'ingredients':[P(1536),J('white_wool',384),J('string',192),J('iron_ingot',128)]})
w(D+'dockyard_recipes/rowboat.json',{'build_time':1200,'ingredients':[P(32),J('stick',4)]})
w(R+'pack.mcmeta',{'pack':{'description':'Not So Small Ships','pack_format':34}})
