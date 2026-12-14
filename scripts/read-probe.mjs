import { readFileSync } from 'node:fs'
import { basename } from 'node:path'
import assert from 'node:assert/strict'

// 输入仅为隔离包发出的各帧时间。不读取日志、对话或系统其他应用的数据。
function parse(text) {
  const groups = new Map()
  for (const line of text.split(/\r?\n/)) {
    if (!line.startsWith('PORTA_FRAME,')) continue
    const [,scene,...fields] = line.split(',')
    assert.ok(['control','opening','scroll','stream'].includes(scene) && fields.length===12,'invalid frame')
    assert.ok(fields.every(x=>/^-?\d+$/.test(x)), 'bad timestamp')
    const [round,intended,v,t,animation,layout,draw,sync,commands,swap,budget,missing] = fields.map(Number)
    assert.ok(round>=1 && round<=4 && v>=0 && t>0 && missing>=0, 'invalid sample')
    const key = scene + round
    if (!groups.has(key)) groups.set(key,[])
    const samples = groups.get(key)
    const gap = samples.length ? v-samples.at(-1).v : null
    samples.push({scene,round,intended,v,t,ui:animation+layout+draw,sync,commands,swap,budget,missing,gap})
  }
  assert.ok(groups.size, 'no frame data')
  return groups
}
function summary(name, frames) {
  const pct = (key,p) => {
    const v = frames.map(r=>r[key]).filter(x=>x!=null && x>=0).sort((a,b)=>a-b)
    return v.length?(v[Math.floor(v.length*p)]/1000).toFixed(1):'-'
  }
  const over=frames.filter(r=>r.budget>0 && r.t>r.budget).length
  const limits=frames.filter(r=>r.budget>0).length
  const lost=frames.reduce((n,r)=>n+r.missing,0)
  return [name,frames.length,limits?over+'/'+limits:'-',lost,pct('gap',.5),pct('gap',.9),
    pct('ui',.9),pct('commands',.9),pct('swap',.9),pct('t',.9)].join(' ')
}
const demo='PORTA_FRAME,opening,1,0,0,8000,30,50,100,20,300,120,16666,0'
assert.equal(summary('a',parse(demo).get('opening1')),'a 1 0/1 0 - - 0.2 0.3 0.1 8.0')
assert.match(summary('a',parse(demo.replace('8000','29000')).get('opening1')),/1\/1/)
assert.throws(()=>parse(demo.replace('8000','')),/timestamp/)
assert.throws(()=>parse(''),/no frame/)
if (process.argv.length===2) console.log('PASS probe parser')
for (const path of process.argv.slice(2)) {
  const groups=parse(readFileSync(path,'utf8'))
  const rows=[...groups.values()].flat()
  console.log(basename(path),'frames over/budget lost gap50 gap90 ui90 issue90 swap90 total90 (ms)')
  for (const scene of new Set(rows.map(r=>r.scene))) {
    const set = rows.filter(r=>r.scene===scene)
    for (let i=1;i<=4;i++) assert.ok(groups.get(scene+i)?.length>=8,'incomplete '+scene+i)
    if (process.env.PORTA_ROUNDS) for (let i=1;i<=4;i++) console.log(summary(scene+i,groups.get(scene+i)))
    console.log(summary(scene,set))
    if(scene==='opening' || scene==='control') {
      const gaps=[]
      for(let i=1;i<=4;i++) {
        const flights=groups.get(scene+i).filter(r=>r.v>=700000 && r.v<1150000 && r.gap>0)
        gaps.push(flights.length?(Math.max(...flights.map(r=>r.gap))/1000).toFixed(1):'-')
      }
      console.log('  max gap by round (700–1150 ms)',gaps.join(' '))
    }
    // 以场景触发时钟分段，首帧包含页面构造，不等同于动画进度或最终显示。
    if (scene==='opening' || scene==='control') {
      for(const [label,a,b] of [['assemble',0,790],['dock',790,1355],['arrive',1355,Infinity]]) {
        console.log(summary('  '+label,set.filter(r=>r.v>=a*1000 && r.v<b*1000)))
      }
    }
  }
}
