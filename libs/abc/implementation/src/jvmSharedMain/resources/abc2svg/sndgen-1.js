// abc2svg - ABC to SVG translator
// @source: https://chiselapp.com/user/moinejf/repository/abc2svg
// Copyright (C) 2014-2026 Jean-François Moine - LGPL3+
// sndgen.js - sound generation

if(!abc2svg)
var abc2svg={}
abc2svg.tmp_tb={grave:30,lento:40,largo:50,adagio:66,andante:86,moderato:96,allegretto:112,allegro:130,vivace:150,presto:180,prestissimo:210}
function ToAudio(){return{add:function(first,voice_tb,cfmt){var toaud=this,C=abc2svg.C,p_time=0,abc_time=0,play_fac=C.BLEN/4*120/60,dt,s_m,d,s=first,rst=s,rst_fac,rsk=[],b_tim,b_typ
function get_beat(){var s=first.p_v.meter
if(!s.a_meter[0])
return C.BLEN/4
if(!s.a_meter[0].bot)
return(s.a_meter[1]&&s.a_meter[1].top=='|')?C.BLEN/2:C.BLEN/4
if(s.a_meter[0].bot=="8"&&s.a_meter[0].top%3==0)
return C.BLEN/8*3
return C.BLEN/s.a_meter[0].bot|0}
function def_beats(){var i,s2,s3,tim,nb,npv=cfmt.playbeats.split(/\s+/),beat=get_beat(),d=first.p_v.meter.wmeasure,v=voice_tb.length,p_v={id:"_beats",v:v,sym:{type:C.BLOCK,v:v,subtype:"midiprog",chn:9,instr:16384,ts_prev:first}},s={type:C.NOTE,v:v,p_v:p_v,dur:beat,nhd:0,notes:[{midi:37}]}
i=Number(npv[0])
if(!isNaN(i))
d*=i
i=Number(npv[1])
if(!isNaN(i))
s.notes[0].midi=i
for(s2=first;s2;s2=s2.ts_next){if(s2.bar_type&&s2.time){nb=(d+first.p_v.meter.wmeasure-s2.time)/beat|0
abc_time=-beat*nb
break}}
s2=p_v.sym
for(s3=first;s3&&!s3.time;s3=s3.ts_next){if(s3.type==C.TEMPO){s3=Object.create(s3)
s3.v=v
s3.p_v=p_v
s3.prev=s3.ts_prev=s2
s2.next=s2.ts_next=s3
s2=s3
play_fac=set_tempo(s2)
break}}
voice_tb[v]=p_v
p_v.sym.p_v=p_v
first.time=s2.time=tim=abc_time
if(s3)
p_v.sym.time=tim
for(i=0;i<nb;i++){s3=Object.create(s)
s3.time=tim
s3.prev=s2
s2.next=s3
s3.ts_prev=s2
s2.ts_next=s3
s2=s3
tim+=beat}
s2.ts_next=first.ts_next
s2.ts_next.ts_prev=s2
first.ts_next=p_v.sym
rst=s2.ts_next}
function build_parts(first){var i,j,c,n,v,s=first,p=s.parts,st=[],r=""
for(i=0;i<p.length;i++){c=p[i]
switch(c){case'.':continue
case'(':st.push(r.length)
continue
case')':j=st.pop()
if(j==undefined)
j=r.length
continue}
if(c>='A'&&c<='Z'){j=r.length
r+=c
continue}
n=Number(c)
if(isNaN(n))
break
v=r.slice(j)
if(r.length+v.length*n>128)
continue
while(--n>0)
r+=v}
s.parts=r
s.p_s=[]
while(1){s=s.ts_next
if(!s)
break
if(s.part){s.part1=first
v=s.part.text[0]
for(i=0;i<first.parts.length;i++){if(first.parts[i]==v)
first.p_s[i]=s}}}}
function relink(s,dt){var s2
s.time+=dt
if(s.dur)
s.dur-=dt
s.seqst=1
if(dt<0){s2=s
do{s2=s2.prev}while(s2&&!s2.dur)
if(s2){s2.dur+=dt
s2.pdur=s2.dur/play_fac
while(s2&&s2.time>=s.time)
s2=s2.prev
if(s2)
s2=s2.next}}else{s2=s.ts_next
while(s2&&s2.time<s.time)
s2=s2.ts_next}
if(s2&&s2!=s&&s2!=s.ts_next){s.ts_prev.ts_next=s.ts_next
if(s.ts_next)
s.ts_next.ts_prev=s.ts_prev
s.ts_prev=s2.ts_prev
s.ts_next=s2
if(s2.ts_prev)
s2.ts_prev.ts_next=s
s.ts_next.ts_prev=s
if(s2.time==s.time)
s2.seqst=0}else if(s.ts_next){s.ts_next.seqst=1}}
function gen_grace(s){if(s.midgen)
return s
s.midgen=1
var g,i,n,t,d,prev,s2,next=s.next
n=0
for(g=s.extra;g;g=g.next)
n++
prev=s.prev
while(prev&&!prev.dur)
prev=prev.prev
if(prev&&(s.sappo||!next||next.type!=C.NOTE)){if(s.sappo){d=C.BLEN/16
if(d>prev.dur/3)
d=prev.dur/3}else{d=prev.dur/2}
if(s.fmt.gracedur!=null)
d*=s.fmt.gracedur
s2=s.ts_next
relink(s,-d)
s.ptim-=d/play_fac}else{d=next.dur/12
if(!(d&(d-1)))
d=next.dur/2
else
d=next.dur/3
if(s.p_v.key.k_bagpipe)
d/=2
if(d/n<24)
d=24*n
if(s.sappo&&d>C.BLEN/16)
d=C.BLEN/16
if(s.fmt.gracedur!=null)
d*=s.fmt.gracedur
relink(next,d)
s2=s.ts_next}
s.dur=d
s.pdur=d/play_fac
d/=n*play_fac
t=0
for(g=s.extra;g;g=g.next){g.dtim=t
g.pdur=d
t+=d}
return s2.ts_prev}
function set_tempo(s){if(!s.tempo&&!s.new_beat){var p=(s.tempo_str1||s.tempo_str2)
if(!p)
return play_fac
var upm=abc2svg.tmp_tb[p.toLowerCase()]
if(!upm)
return play_fac
upm*=C.BLEN/240
if(!s_m.a_meter)
return upm
if(!s_m.a_meter[0].bot)
return(s_m.a_meter[1]&&s_m.a_meter[1].top=='|')?upm*2:upm
if(s_m.a_meter[0].bot=="8"&&!(s_m.a_meter[0].top%3))
return upm/2*3
return upm*s_m.a_meter[0].bot/4}
var i,d=0,n=s.tempo_notes.length
for(i=0;i<n;i++)
d+=s.tempo_notes[i]
if(s.new_beat)
return play_fac*s.new_beat/d
return d*s.tempo/60}
function set_variant(s){var d,n=s.text.match(/[1-8]-[2-9]|[1-9,.]|[^\s]+$/g)
while(1){d=n.shift()
if(!d)
break
if(d[1]=='-')
for(i=d[0];i<=d[2];i++)
rsk[i]=s
else if(d>='1'&&d<='9')
rsk[Number(d)]=s
else if(d!=',')
rsk.push(s)}}
if(abc2svg.swing)
abc2svg.swing.swing(first,voice_tb,cfmt)
if(cfmt.chord)
abc2svg.genchrd(first,voice_tb,cfmt)
if(cfmt.drum)
abc2svg.gendrum(s,voice_tb,cfmt)
s_m=first.p_v.meter
if(cfmt.playbeats&&first.p_v.meter.wmeasure!=1)
def_beats()
if(s.parts)
build_parts(s)
rst_fac=play_fac
while(s){if(s.noplay){s=s.ts_next
continue}
dt=s.time-abc_time
if(dt!=0){p_time+=dt/play_fac
abc_time=s.time}
s.ptim=p_time
if(s.part){rst=s
rst_fac=play_fac}
switch(s.type){case C.BAR:if(s.time!=b_tim){b_tim=s.time
b_typ=0}
if(s.text&&rsk.length>1&&s.text[0]!='1'){if(b_typ&1)
break
b_typ|=1
set_variant(s)
play_fac=rst_fac
rst=rsk[0]}
if(s.bar_type[0]==':'){if(b_typ&2)
break
b_typ|=2
s.rep_p=rst
if(rst==rsk[0])
s.rep_v=rsk
if(!s.text)
rst=s}
if(s.text){if(s.text[0]=='1'){if(b_typ&1)
break
b_typ|=1
if(s.bar_type.slice(-1)==':')
rst=s
s.rep_s=rsk=[rst]
if(rst.bar_type&&rst.bar_type.slice(-1)!=':')
rst.bar_type+=':'
set_variant(s)
rst_fac=play_fac}}else if(s.bar_type.slice(-1)==':'){if(b_typ&4)
break
b_typ|=4
rst=s
rst_fac=play_fac}
break
case C.GRACE:s=gen_grace(s)
break
case C.REST:case C.NOTE:d=s.dur
d/=play_fac
s.pdur=d
break
case C.METER:s_m=s
break
case C.TEMPO:play_fac=set_tempo(s)
break}
s=s.ts_next}}}}
abc2svg.play_next=function(po){function do_tie(not_s,d){var i,s=not_s.s,C=abc2svg.C,v=s.v,end_time=s.time+s.dur,repv=po.repv
while(1){s=s.ts_next
if(!s||s.time>end_time)
break
if(s.type==C.BAR){if(s.rep_p){if(!po.repn){s=s.rep_p
end_time=s.time}}
if(s.rep_s){if(!s.rep_s[repv])
break
s=s.rep_s[repv++]
end_time=s.time}
while(s.ts_next&&!s.ts_next.dur)
s=s.ts_next
continue}
if(s.time<end_time||!s.ti2)
continue
i=s.notes.length
while(--i>=0){note=s.notes[i]
if(note.tie_s==not_s){d+=s.pdur/po.conf.speed
return note.tie_e?do_tie(note,d):d}}}
return d}
function set_ctrl(po,s2,t){var i,p_v=s2.p_v,s={subtype:"midictl",p_v:p_v,v:s2.v}
p_v.vol=p_v.pan=undefined
for(i in p_v.midictl){s.ctrl=Number(i)
s.val=p_v.midictl[i]
po.midi_ctrl(po,s,t)}
for(s=p_v.sym;s!=s2;s=s.next){if(s.subtype=="midictl"){po.midi_ctrl(po,s,t)}else if(s.subtype=='midiprog'){po.v_c[s.v]=s.chn
if(s.instr!=undefined)
po.c_i[po.v_c[s.v]]=s.instr
po.midi_prog(po,s)}}
i=po.v_c[s2.v]
if(i==undefined)
po.v_c[s2.v]=i=s2.v<9?s2.v:s2.v+1
if(po.c_i[i]==undefined)
po.c_i[i]=0
while(p_v.voice_down){p_v=p_v.voice_down
po.v_c[p_v.v]=i}
po.p_v[s2.v]=true}
function play_cont(po){var d,i,st,m,n,note,g,s2,t,maxt,now,p_v,C=abc2svg.C,s=po.s_cur
function var_end(s){var i,s2,s3,a=s.rep_v||s.rep_s
ti=0
for(i=1;i<a.length;i++){s2=a[i]
if(s2.time>ti){ti=s2.time
s3=s2}}
for(s=s3;s!=po.s_end;s=s.ts_next){if(s.time==ti)
continue
if(s.rbstop==2)
break}
po.repv=1
return s}
while(s.noplay){s=s.ts_next
if(!s||s==po.s_end){if(po.onend)
po.onend(po.repv)
return}}
t=po.stim+s.ptim/po.conf.speed
now=po.get_time(po)
if(po.conf.new_speed){po.stim=t-s.ptim/po.conf.new_speed
po.conf.speed=po.conf.new_speed
po.conf.new_speed=0}
maxt=t+po.tgen
po.timouts=[]
s2=null
while(1){if((!s||s.part1)&&po.ps){s2=po.ps[++po.i_p]
if(!s2)
s=s2=null
po.repv=1}
if(!s2&&po.s_loop&&(!s||s==po.s_end)&&!po.stop){po.i_p=0
s2=po.ps?po.ps[0]:po.s_loop.ts_next
if(s2.p_v.id=="_beats"){while(s2?.p_v.id=="_beats")
s2=s2.ts_next}
po.repn=0
po.repv=1
po.repp=null}
if(s2){s=s2
s2=null
po.stim=t-s.ptim/po.conf.speed
t=po.stim+s.ptim/po.conf.speed
while(s&&!s.dur)
s=s.ts_next}
if(!s||s==po.s_end||po.stop){if(po.onend)
setTimeout(po.onend,(t-now+d)*1000,po.repv)
po.s_cur=s
return}
if(s.noplay){s=s.ts_next
continue}
if(t>maxt)
break
switch(s.type){case C.BLOCK:if(s.subtype=="midictl"){po.midi_ctrl(po,s,t)}else if(s.subtype=='midiprog'){po.v_c[s.v]=s.chn
if(s.instr!=undefined)
po.c_i[po.v_c[s.v]]=s.instr
po.midi_prog(po,s)
p_v=s.p_v
while(p_v.voice_down){p_v=p_v.voice_down
po.v_c[p_v.v]=s.chn}}
break
case C.GRACE:if(!po.p_v[s.v])
set_ctrl(po,s,t)
for(g=s.extra;g;g=g.next){d=g.pdur/po.conf.speed
for(m=0;m<=g.nhd;m++){note=g.notes[m]
if(!note.noplay)
po.note_run(po,g,note.midi,t+g.dtim,d)}}
break
case C.NOTE:case C.REST:if(!po.p_v[s.v])
set_ctrl(po,s,t)
d=s.pdur/po.conf.speed
if(s.type==C.NOTE){for(m=0;m<=s.nhd;m++){note=s.notes[m]
if(note.tie_s||note.noplay)
continue
po.note_run(po,s,note.midi,t,note.tie_e?do_tie(note,d):d)}}
if(po.onnote&&s.istart){i=s.istart
st=(t-now)*1000
po.timouts.push(setTimeout(po.onnote,st,i,true))
if(d>2)
d-=.1
setTimeout(po.onnote,st+d*1000,i,false)}
break}
if(!s.bar_type){if(s.ts_next){s=s.ts_next
if(s.ptim!=s.ts_prev.ptim)
t=po.stim+s.ptim/po.conf.speed}else{if(s.p_dur)
t+=s.pdur/po.conf.speed
s=null}
continue}
if(s.rep_p){if(s.rep_p!=po.repp){po.repv=1
po.repp=s.rep_p}
if(s.rep_v){n=s.rep_v.length}else{n=s.bar_type.match(/(:+)[|[\]]/)
n=(n?n[1].length:1)+2}
if(++po.repv<n){po.repn=true
s2=s.rep_p
continue}
po.repn=false
po.repv=1}
if(s.bar_type.slice(-1)==':')
po.repv=1
if(s.rep_s){s2=s.rep_s[po.repv]
if(s2){if(s2.rep_p&&s2.rep_p!=po.repp){po.repv=1
po.repp=s2.rep_p
s2=s.rep_s[po.repv]}
po.repn=false
if(s2!=s)
continue
s2=null}else{s2=var_end(s)
continue}}
do{s=s.ts_next}while(s&&!s.seqst)}
po.s_cur=s
po.timouts.push(setTimeout(play_cont,(t-now)*1000
-300,po))}
function get_part(po){var s,i,s_p
for(s=po.s_cur;s;s=s.ts_prev){if(s.parts){po.i_p=-1
po.ps=s.p_s
return}
if(s.bar_type){if(s.text&&po.repv==1){i=parseInt(s.text)
if(i)
po.repv=i}
if(s.rep_p)
po.repp??=s.rep_p}
s_p=s.part1
if(!s_p||!s_p.p_s)
continue
for(i=0;i<s_p.p_s.length;i++){if(s_p.p_s[i]==s){po.i_p=i-(po.s_cur==s?1:0)
po.ps=s_p.p_s
return}}}}
if(po.stop){if(po.onend)
po.onend(po.repv)
return}
if(!po.repv)
po.repv=1
get_part(po)
po.stim=po.get_time(po)+.3
-po.s_cur.ptim/po.conf.speed
po.p_v=[]
play_cont(po)}
if(typeof module=='object'&&typeof exports=='object')
exports.ToAudio=ToAudio
