import { readFileSync } from 'node:fs'
import { basename } from 'node:path'
import { strict as assert } from 'node:assert'

// gfxinfo framestats 还会在后面重复窗口统计。每轮只统计第一个完整进程块。
function processSample(input) {
  const data = input.split('** Graphics info for pid ')[1] ?? input
  const block = data.split('---PROFILEDATA---')[0]
  const one = name => {
    const field = block.match(new RegExp('^' + name + ': +([0-9]+)', 'm'))
    if (!field) throw new Error('missing ' + name)
    return Number(field[1])
  }
  const count = one('Total frames rendered')
  const jank = one('Janky frames')
  if (!count || jank > count) throw new Error('invalid counters')
  return {count, jank, p50: one('50th percentile'), p90: one('90th percentile')}
}

const valid = 'Total frames rendered: 80\nJanky frames: 9 (11.25%)\n50th percentile: 18ms\n90th percentile: 32ms\n'
assert.equal(processSample(valid + valid).count,80)
assert.throws(() => processSample(valid.replace('80','0')), /invalid counters/)
assert.throws(() => processSample(valid.replace('9 (','81 (')), /invalid counters/)
assert.throws(() => processSample(valid.replace('Janky frames:', 'Janky frames (legacy):')), /missing/)

// framestats 的列与顺序会随系统版本变化。保留旧版纯摘要输入，原始样本只取首个窗口。
// 这些时间段有并行和等待，不可相加或当成本机 GPU 耗时。
function stages(input) {
  const block = input.split('---PROFILEDATA---')[1]
  if (!block) return null
  const [header, ...lines] = block.trim().split(/\r?\n/)
  const names = header.split(',').map(s => s.trim())
  const ids = ['Flags','HandleInputStart','SyncQueued','SyncStart','SwapBuffers','SwapBuffersCompleted']
    .map(name => names.indexOf(name))
  if (ids.includes(-1)) return null
  const rows = []
  for (const line of lines) {
    const values = line.split(',')
    const [flag,input,queued,sync,swap,done] = ids.map(i =>
      /^\d+$/.test(values[i] ?? '') ? Number(values[i]) : NaN)
    if (flag !== 0 || ![input,queued,sync,swap,done].every(Number.isSafeInteger) ||
      !(input > 0 && input <= queued && queued <= sync && sync <= swap && swap <= done)) continue
    rows.push([queued-input,sync-queued,done-swap])
  }
  if (!rows.length) return null
  const stage = index => {
    const sorted = rows.map(r => r[index]).sort((a,b) => a-b)
    const ms = p => (sorted[Math.floor(sorted.length*p)]/1e6).toFixed(1)
    return ms(.5) + '/' + ms(.9)
  }
  return {samples:rows.length, ui:stage(0), queued:stage(1), swap:stage(2)}
}
const frameExample = [
  '---PROFILEDATA---',
  'Flags,HandleInputStart,SyncQueued,SyncStart,SwapBuffersCompleted,SwapBuffers,',
  '0,100,1000100,3000100,8500100,4000100,',
  '1,100,1000100,3000100,99000100,4000100,',
  '0,200,100,3000100,99000100,4000100,',
  '0,100,,3000100,99000100,4000100,',
  '---PROFILEDATA---'
].join('\n')
assert.deepEqual(stages(frameExample+frameExample),{samples:1,ui:'1.0/1.0',queued:'2.0/2.0',swap:'4.5/4.5'})
assert.equal(stages(frameExample.replace('SyncQueued','Unknown')),null)
assert.equal(stages(valid),null)

const paths = process.argv.slice(2)
if (!paths.length) {
  console.log('PASS frame parser. Supply one gfxinfo framestats text file per replay.')
} else {
  const percent = (a,b) => (100*a/b).toFixed(2) + '%'
  const runs = paths.map(path => {
    const data = readFileSync(path,'utf8')
    return {file:basename(path),...processSample(data),stages:stages(data)}
  })
  let count = 0, jank = 0
  for (const row of runs) {
    count += row.count
    jank += row.jank
    console.log(row.file, row.jank + '/' + row.count, percent(row.jank,row.count), row.p50+'ms',row.p90+'ms')
  }
  console.log('total',jank + '/' + count,percent(jank,count))
  if (runs.some(row => row.stages)) {
    console.log('first window, unflagged samples, P50/P90 ms')
    for (const {file,stages:s} of runs) {
      if (s) console.log(file,s.samples,'ui',s.ui,'queued',s.queued,'swap',s.swap)
    }
  }
}
