import { readFileSync, existsSync } from 'node:fs'
import { strict as assert } from 'node:assert'
import { fileURLToPath } from 'node:url'

const file = p => fileURLToPath(new URL('../' + p, import.meta.url))
const read = p => readFileSync(file(p), 'utf8')
const spec = JSON.parse(read('shared/presentation.json'))
const root = 'android/src/main/java/com/hlhaya/porta/'
const home = read(root + 'ChatPage.java')
const android = home + read(root + 'MainActivity.java') + read(root + 'Ui.java')
const swift = read('ios/Porta/PortaApp.swift')
const iosHome = swift.slice(swift.indexOf('private struct Home'), swift.indexOf('private struct History'))

function checkHome(source) {
  assert.ok(source.includes(spec.title) && source.includes(spec.hint), 'missing conversation entry')
  assert.doesNotMatch(source, /中转站|API Key|服务地址|连接电脑/, 'connection setting exposed on home')
}
for (const code of [home, iosHome]) checkHome(code)
assert.throws(() => checkHome(home + '"设置中转站"'), /exposed/)
for (const code of [android, swift]) {
  for (const s of [...spec.shortcuts, ...spec.modeNames, '开场动画']) assert.ok(code.includes(s),s)
  for (const colors of Object.values(spec.appearance))
    for (const hex of Object.values(colors)) assert.ok(code.toLowerCase().includes(hex),hex)
}
assert.ok(read(root + 'Motion.java').includes('areAnimatorsEnabled()'))
assert.ok(swift.includes('accessibilityReduceMotion'))
const pbx = read('ios/Porta.xcodeproj/project.pbxproj')
const definitions = [...pbx.matchAll(/^\s*([A-F0-9]{24}) = \{/gm)].map(m => m[1])
const ids = new Set(definitions)
assert.equal(definitions.length, ids.size, 'duplicate project object')
for (const m of pbx.matchAll(/\b[A-F0-9]{24}\b/g)) assert.ok(ids.has(m[0]),m[0])
for (const filename of ['PortaApp.swift','ChatStore.swift']) {
  assert.ok(pbx.includes('path = '+filename+';') && existsSync(file('ios/Porta/' + filename)))
}
assert.ok(!read('android/build.ps1').includes('..\\..\\artwork'))
assert.equal(read('android/src/main/AndroidManifest.xml').match(/<uses-permission/g)?.length, 1)
console.log('PASS mobile presentation, home regression, Android manifest and iOS project references')
