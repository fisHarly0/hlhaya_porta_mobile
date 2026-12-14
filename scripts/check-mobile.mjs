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
for (const filename of ['PortaApp.swift','ChatStore.swift','Opening.swift','RichReply.swift','ReadingStyles.swift','Personal.swift']) {
  assert.ok(pbx.includes('path = '+filename+';') && existsSync(file('ios/Porta/' + filename)))
}
assert.ok(!read('android/build.ps1').includes('..\\..\\artwork'))
assert.equal(read('android/src/main/AndroidManifest.xml').match(/<uses-permission/g)?.length, 1)

// 折面须和原始图标一致。首页和开场复用同一绘制器，防止切换时标志突然变形。
const drawing = read('artwork/06-p01.svg')
const androidMark = read(root + 'PortaMark.java')
const iosMark = read('ios/Porta/Opening.swift')
const paths = [...drawing.matchAll(/<path d="([^"]+)"/g)].map(m => m[1])
function verifyFaces(source) {
  const compact = source.replace(/\s/g,'')
  for (const d of paths) {
    // V 命令沿用上一个点的 x，展开后再核对两端的坐标。
    const coords = []
    for (const part of d.trim().split(/\s+(?=[A-Za-z])/)) {
      if (part === 'Z') continue
      const values = part.slice(1).trim().split(/\s+/).map(Number)
      if (part[0] === 'V') values.unshift(coords.at(-2))
      else assert.match(part, /^[ML]/)
      assert.ok(values.length === 2 && values.every(Number.isFinite))
      coords.push(...values)
    }
    const points = coords.join(',')
    assert.ok(compact.includes(points),'logo geometry mismatch')
  }
}
assert.equal(paths.length,3)
verifyFaces(androidMark)
verifyFaces(iosMark)
assert.throws(() => verifyFaces(androidMark.replace('128,42','130,42')),/geometry mismatch/)
assert.ok(read(root+'Opening.java').includes('DURATION = '+spec.launchMs))
assert.ok(iosMark.includes('.milliseconds('+spec.launchMs+')'))
assert.ok(read('android/src/main/res/values-v31/launch.xml').includes('windowSplashScreenAnimatedIcon'))
console.log('PASS mobile presentation, home regression, launch timing, original SVG geometry and platform references')

// 契约检查覆盖两端入口。行为和旧数据兼容性由隔离包验证。
const store = read('ios/Porta/ChatStore.swift')
const relay = read(root+'Relay.java')
const client = android + read(root+'HistoryDrawer.java') + read(root+'Transcript.java')
for (const text of [...spec.historyActions,...spec.replyActions,'流式回复','搜索对话']) {
  for (const app of [swift,client]) assert.ok(app.includes(text),text)
}
assert.ok(client.includes('optBoolean("stream",'+spec.streamByDefault+')'))
assert.ok(swift.includes('var stream = '+spec.streamByDefault))
assert.ok(relay.includes('history.length() - '+spec.maxTurnsSent*2))
assert.ok(store.includes('previous.suffix('+spec.maxTurnsSent*2+')'))
for (const source of [relay,store]) {
  assert.ok(source.includes('text/event-stream') && source.includes('[DONE]'))
}
const assertIsolation = code => {
  assert.ok(code.includes('request==active') && code.includes('request != active'), 'late network callback')
  assert.ok(!code.includes('messages.put(history.getJSONObject'), 'metadata leaked to payload')
}
assertIsolation(client + relay)
assert.throws(() => assertIsolation(client.replace('request==active','true') + relay),/late network callback/)
assert.throws(() => assertIsolation(client + relay + 'messages.put(history.getJSONObject(i))'),/metadata leaked/)
function checkDraftSwitch(source) {
  const save = source.slice(source.indexOf('func save(_ next: Service)'), source.indexOf('func stop()'))
  assert.ok(source.includes('!service.key.isEmpty && !newChatDraft.isEmpty') &&
    save.includes('guard !requiresCleanup(for:next)') && !save.includes('clearHistory(') &&
    save.indexOf('try persist()') >= 0 && save.indexOf('try persist()') < save.indexOf('try next.write()'),
    'draft lost on service switch')
}
checkDraftSwitch(store)
assert.throws(() => checkDraftSwitch(store.replace('try next.write()', 'try clearHistory()\n        try next.write()')), /draft lost/)
assert.throws(() => checkDraftSwitch(store.replace(' && !newChatDraft.isEmpty', '')), /draft lost/)
assert.ok(swift.includes('blank.localizedCaseInsensitiveContains(query)') && swift.includes('store.requiresCleanup(for:next)'))
assert.ok(read('LICENSE').startsWith('MIT License'))
console.log('PASS local history, reply actions, request isolation and streaming contract')

// 防止长回复跨过旧阈值后丢失格式，及搜索时从命中处一路渲染到结尾。
const transcript = read(root+'Transcript.java')
const formatted = read(root+'ReplyBody.java')
const markup = read('ios/Porta/RichReply.swift')
function readerCheck(view,body) {
  assert.doesNotMatch(view,/text\.length\(\)\s*<=\s*4096/,'long reply loses formatting')
  assert.ok(view.includes('batch(first,true)') && view.includes('hasNewer()'), 'unbounded search')
  assert.ok(body.includes('closes(line,fence)') && body.includes('if(fence!=null)') &&
    body.includes('removeViews(fixed,') && !body.includes('removeAllViews('),'unstable stream')
}
readerCheck(transcript,formatted)
assert.throws(()=>readerCheck(transcript+'text.length()<=4096',formatted),/loses formatting/)
assert.throws(()=>readerCheck(transcript.replace('batch(first,true)','data.length()'),formatted),/unbounded search/)
assert.throws(()=>readerCheck(transcript,formatted.replaceAll('closes(line,fence)','true')),/unstable stream/)
assert.ok(markup.includes('StreamingSections') && store.includes('sections.update(partial)'))
assert.ok(read('ios/Porta/ReadingStyles.swift').includes('复制代码') && swift.includes('RichReply(source:line.content).equatable()'))
assert.ok(read(root+'Keyboard.java').includes('WindowInsets.Type.ime()') && swift.includes('typing && following'))
assert.ok(read(root+'Opening.java').includes('sealed=ms>=790') && iosMark.includes('MarkLayer(time:min(time,790)'))
console.log('PASS message windows, streamed Markdown, IME and logo handoff')

// 两端的阅读动作应能从无障碍入口找到。检查收尾和手势优先级，设备行为另测。
const styling = read('ios/Porta/ReadingStyles.swift')
for (const label of spec.readingActions) {
  assert.ok(formatted.includes(label) && (styling + markup).includes(label),label)
}
assert.ok(markup.includes('case .pendingMath') && swift.includes('source:sections.tail,streaming:true'))
assert.ok(formatted.includes('Formula.parse(') && formatted.includes('CodeColor.style('))
const flow = read(root+'ReplyFlow.java')
const swipe = read(root+'SwipeRoot.java')
const hint = read(root+'RefreshHint.java')
function checkReading(view, queue, gestures, rate) {
  assert.ok(queue.includes('view.postOnAnimation(') && queue.includes('view.removeCallbacks(') &&
    queue.includes('view.display(text,true)') && view.includes('flow.end(raw)') &&
    view.includes('flow.end(value)'), 'pending frame after stop')
  assert.ok(gestures.includes('instanceof HorizontalScrollView') && gestures.includes('instanceof EditText')
    && gestures.includes('hasSelection()') && gestures.includes('ACTION_CANCEL'), 'drawer steals touch')
  assert.ok(rate.includes('getAlternativeRefreshRates()') && rate.includes('isPowerSaveMode()') &&
    rate.includes('preferredRefreshRate=0') && !/preferredDisplayModeId\s*=(?!=)/.test(rate), 'forced refresh mode')
}
checkReading(transcript,flow,swipe,hint)
assert.throws(()=>checkReading(transcript.replace('flow.end(raw)',''),flow,swipe,hint),/pending frame/)
assert.throws(()=>checkReading(transcript,flow,swipe.replace('instanceof HorizontalScrollView',''),hint),/steals touch/)
assert.throws(()=>checkReading(transcript,flow,swipe,hint+'lp.preferredDisplayModeId=1'),/forced refresh/)
assert.match(read('ios/Porta/Info.plist'),/<key>CADisableMinimumFrameDurationOnPhone<\/key>\s*<true\/>/)
assert.equal(pbx.match(/INFOPLIST_FILE = Porta\/Info\.plist;/g)?.length,2)
assert.ok(android.includes('refresh.clear()') && read(root+'Opening.java').includes('refresh.clear()'))
console.log('PASS reading actions, frame cancellation, touch priority and refresh preferences')

function timing(assembly, ios) {
  const start=spec.flightStartMs
  const duration=spec.flightEndMs-start
  assert.ok(start<765 && duration>0 && spec.flightEndMs<spec.launchMs,'pause before handoff')
  assert.ok(assembly.includes('ease((time-'+start+')/'+duration+')') &&
    assembly.includes('float fly=travel(ms)') &&
    ios.includes('smooth((time-'+start+')/'+duration+')'), 'different handoff')
}
const entrance=read(root+'Opening.java')
timing(entrance,iosMark)
assert.throws(()=>timing(entrance.replace('travel(ms)','ease((ms-910)/445)'),iosMark),/different handoff/)
function tracking(source) {
  assert.ok(source.includes('glide.stop()') && source.includes('!touching') &&
      source.includes('manual && nearEnd()') && source.includes('anchor.getTop()-before') &&
      source.includes('group.postOnAnimation(this)'), 'reading position lost')
}
tracking(transcript)
assert.throws(()=>tracking(transcript.replaceAll('glide.stop()', '')),/reading position lost/)
assert.ok(formatted.includes('tail.append(') && formatted.includes('tail.setText(ReplyText.format('))
console.log('PASS continuous logo travel and reading position')

// 两种展示字段只在接收侧使用。历史序列化可以带摘要，请求必须手选角色和正文。
const thought = read(root+'Thought.java') + read(root+'ThoughtPanel.java')
function checkNotes(a, i, request) {
  for (const label of spec.thoughtLabels)
    for (const ui of [a,i]) assert.ok(ui.includes(label),'missing thought label')
  for (const key of ['reasoning_content','reasoning_summary'])
    for (const parser of [a,i]) assert.ok(parser.includes(key),'missing thought field')
  assert.ok(a.includes('LIMIT='+spec.thoughtLimit) && i.includes(spec.thoughtLimit+' - text.utf16.count'))
  const send = request.slice(request.indexOf('static JSONObject payload('),request.indexOf('static Problem status('))
  const post = i.slice(i.indexOf('var messages = previous.suffix'),i.indexOf('let config = URLSessionConfiguration'))
  for (const payload of [send,post]) {
    assert.ok(payload.includes('"role"') && payload.includes('"content"'), 'missing chat body')
    assert.doesNotMatch(payload,/reasoning_|thought/i,'thought sent as context')
  }
}
const iosThought = store + styling
checkNotes(thought,iosThought,relay)
assert.throws(()=>checkNotes(thought.replace('reasoning_content','other'),iosThought,relay),/missing thought field/)
assert.throws(()=>checkNotes(thought,iosThought.replace('"content":$0.content','"content":$0.thought'),relay),/sent as context/)
assert.throws(()=>checkNotes(thought,iosThought,relay.replace('line.getString("role")','line.getString("reasoning_content")')),/sent as context/)
console.log('PASS thought fields, bounded local notes and request isolation')

const spaces = read(root+'Spaces.java')
const personal = read('ios/Porta/Personal.swift')
function verifyPersonal(androidSource, iosSource) {
  for (const source of [androidSource,iosSource]) {
    for (const required of ['https://api.hlhaya.cn/v1','days=90&timezone=Asia%2FTaipei&start_date=',
        'daily_usage','actual_cost','quota_limited','钱包余额','密钥剩余额度','退出授权']) {
      assert.ok(source.includes(required),'missing personal contract '+required)
    }
  }
  assert.ok(androidSource.includes('vault.enqueue(spaces.local,') &&
    androidSource.includes('spaces.leave(); switchSpace(HOME)') &&
    androidSource.includes('active=local; secret=""; report=null;') &&
    !androidSource.includes('space.put("key",'),'guest and official mixed')
  assert.ok(iosSource.includes('scope == spaceID') && iosSource.includes('store.spaceID == id') &&
    iosSource.includes('AES.GCM.open') && iosSource.includes('AES.GCM.seal') &&
    iosSource.includes('guard !official else') && iosSource.includes('suspended = nil'),'scope missing')
}
const a = spaces + client + read(root+'PersonalPage.java')
const i = store + personal
verifyPersonal(a,i)
assert.throws(()=>verifyPersonal(a.replace('vault.enqueue(spaces.local,','vault.enqueue(state,'),i),/guest and official/)
assert.throws(()=>verifyPersonal(a,i.replace('scope == spaceID','true')),/scope missing/)
assert.throws(()=>verifyPersonal(a,i.replace('https://api.hlhaya.cn','https://other.invalid')),/personal contract/)
console.log('PASS official origin, account boundaries and usage fields')
