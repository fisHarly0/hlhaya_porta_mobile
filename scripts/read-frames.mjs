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

const paths = process.argv.slice(2)
if (!paths.length) {
  console.log('PASS frame parser. Supply one gfxinfo framestats text file per replay.')
} else {
  const percent = (a,b) => (100*a/b).toFixed(2) + '%'
  const runs = paths.map(path => ({file:basename(path),...processSample(readFileSync(path,'utf8'))}))
  let count = 0, jank = 0
  for (const row of runs) {
    count += row.count
    jank += row.jank
    console.log(row.file, row.jank + '/' + row.count, percent(row.jank,row.count), row.p50+'ms',row.p90+'ms')
  }
  console.log('total',jank + '/' + count,percent(jank,count))
}
