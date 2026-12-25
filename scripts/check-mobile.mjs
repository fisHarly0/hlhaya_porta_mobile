import { readFileSync, existsSync } from 'node:fs'
import { strict as assert } from 'node:assert'
import { createDecipheriv } from 'node:crypto'
import { fileURLToPath } from 'node:url'

const file = p => fileURLToPath(new URL('../' + p, import.meta.url))
const read = p => readFileSync(file(p), 'utf8')
const spec = JSON.parse(read('shared/presentation.json'))
const root = 'android/src/main/java/com/hlhaya/porta/'
const ui = 'android/src/main/kotlin/com/hlhaya/porta/ui/'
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
for (const filename of ['PortaApp.swift','ChatStore.swift','Opening.swift','RichReply.swift','ReadingStyles.swift','Personal.swift','HistoryMatch.swift',
  'Service.swift','ChatPicture.swift','ChatArchive.swift','BackupPage.swift',
  'Conversation.swift','Reply.swift','AnswerVersions.swift','DraftInputs.swift','DraftMaterial.swift','WordText.swift','VoiceDraft.swift','RequestLog.swift']) {
  assert.ok(pbx.includes('path = '+filename+';') && existsSync(file('ios/Porta/' + filename)))
}
assert.ok(!read('android/build.ps1').includes('..\\..\\artwork'))
const manifestPermissions = [...read('android/src/main/AndroidManifest.xml').matchAll(/<uses-permission\s+android:name="([^"]+)"/g)].map(m => m[1]).sort()
assert.deepEqual(manifestPermissions, [
  'android.permission.FOREGROUND_SERVICE',
  'android.permission.FOREGROUND_SERVICE_MEDIA_PROJECTION',
  'android.permission.FOREGROUND_SERVICE_SPECIAL_USE',
  'android.permission.INTERNET',
  'android.permission.POST_NOTIFICATIONS',
  'android.permission.REQUEST_INSTALL_PACKAGES',
  'android.permission.SYSTEM_ALERT_WINDOW',
], 'unexpected Android permission')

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
// Java 存档契约保留。新页面到位时同时核对实际 Kotlin 实现。
const shell = read(ui+'PortaApp.kt')
assert.doesNotMatch(shell, /中转站|API Key|服务地址|连接电脑/)
assert.match(read(ui+'MainActivity.kt'), /setContent\s*\{\s*PortaApp\(controller\)/)
for (const tag of ['opening_overlay','home_mark','composer_input','composer_send','drawer_root',
  'settings_screen','personal_screen','plaza_sheet']) assert.ok(shell.includes('porta_'+tag), tag)
if (existsSync(file(ui+'ChatScreen.kt'))) checkHome(read(ui+'ChatScreen.kt'))
if (existsSync(file(ui+'PortaMarkCanvas.kt'))) verifyFaces(read(ui+'PortaMarkCanvas.kt').replace(/(\d)[fF]\b/g,'$1'))
assert.deepEqual([spec.launchMs,spec.repeatLaunchMs],[2750,980])
if (existsSync(file(ui+'OpeningOverlay.kt'))) {
  const overlay = read(ui+'OpeningOverlay.kt')
  for (const ms of [spec.launchMs,spec.repeatLaunchMs]) assert.ok(overlay.includes(String(ms)), '开场时序')
}
const controller=read(root+'PortaController.java')
assert.match(controller,/if\(normal==null\)\{\s*ChatBook.put\(spaces.active,"active",index\);\s*vault.enqueue\(spaces.local/)
assert.match(controller,/if\(normal==null\) spaces.record\(data\)/)
assert.match(read('LICENSE'),/MIT License/)

assert.throws(() => verifyFaces(androidMark.replace('128,42','130,42')),/geometry mismatch/)
assert.ok(read(root+'Opening.java').includes('DURATION = '+spec.launchMs))
assert.ok(read(root+'Opening.java').includes('REPEAT_DURATION = '+spec.repeatLaunchMs))
assert.ok(iosMark.includes('.milliseconds('+spec.launchMs+')') && iosMark.includes('.milliseconds('+spec.repeatLaunchMs+')'))
assert.ok(read('android/src/main/res/values-v31/launch.xml').includes('windowSplashScreenAnimatedIcon'))
console.log('PASS mobile presentation, home regression, launch timing, original SVG geometry and platform references')

// 契约检查覆盖两端入口。行为和旧数据兼容性由隔离包验证。
const store = read('ios/Porta/ChatStore.swift') + read('ios/Porta/Conversation.swift') + read('ios/Porta/Reply.swift')
const relay = read(root+'Relay.java')
const client = android + read(root+'HistoryDrawer.java') + read(root+'Transcript.java')
for (const text of [...spec.historyActions,...spec.replyActions,'流式回复','搜索对话']) {
  for (const app of [swift,client]) assert.ok(app.includes(text),text)
}
assert.ok(client.includes('optBoolean("stream",'+spec.streamByDefault+')'))
assert.ok(swift.includes('var stream = '+spec.streamByDefault))
const context = read(root+'ChatContext.java')
function checkWindow(java,ios) {
  for(const [name,key] of [['normal','maxTurnsSent'],['extended','extendedTurns'],['textBytes','contextTextBytes'],['overhead','contextPerMessageBytes']]) {
    for (const source of [java,ios]) {
      const compact = source.replace(/[\s_]/g,'').toLowerCase()
      assert.ok(new RegExp(name.toLowerCase()+'='+spec[key]+'(?![0-9])').test(compact),'context budget '+name)
    }
  }
  assert.ok(java.includes('first-=2') && ios.includes('start -= 2'),'pair boundary')
  assert.ok(ios.includes('extended:current.extendedContext == true') && android.includes('ChatPlan.forChat(book,position,history().length(),text') &&
    read(root+'ChatPlan.java').includes('TurnSelection.plan(history,end,prompt,book.extended(index)'),'per-chat consent')
}
checkWindow(context,store)
assert.throws(()=>checkWindow(context.replace('first-=2','first--'),store),/pair boundary/)
assert.throws(()=>checkWindow(context,store.replace('extended = 64','extended = 32')),/context budget/)
for (const source of [relay,store]) {
  assert.ok(source.includes('text/event-stream') && source.includes('[DONE]'))
}
// 映射漂移会让某一端把截断当成成功。分别比对每种结束原因所属的分支。
function finishCases(code, swift) {
  const groups = {
    stop:['stop','completed','stop_sequence','end_turn'],
    limit:['length','max_tokens','max_output_tokens'],
    filtered:['content_filter','safety','refusal'],
    tool:['tool_calls','function_call','tool_use']
  }
  for (const [state,values] of Object.entries(groups)) {
    const result = swift ? (['stop','limit'].includes(state) ? 'self = .'+state : 'throw Incomplete.'+state)
                         : 'return '+state.toUpperCase()+';'
    const branch = code.split('\n').find(line => line.trim().startsWith('case "') && line.trim().endsWith(result))
    assert.deepEqual((branch?.match(/"[^"]+"/g) || []).map(v=>JSON.parse(v)).sort(),values.sort(),'finish reason '+state)
  }
  assert.ok(code.includes(swift ? 'default: throw Incomplete.invalid' : 'default: return INVALID;'),'unknown finish reason')
}
for (const [source,isSwift] of [[relay,false],[read('ios/Porta/Reply.swift'),true]]) {
  finishCases(source,isSwift)
  assert.throws(()=>finishCases(source.replace('"max_tokens"','"other"'),isSwift),/finish reason limit/)
}
console.log('PASS chat finish reasons across Android and iOS')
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
assert.ok(swift.includes('blank.localizedCaseInsensitiveContains(term)') && swift.includes('store.requiresCleanup(for:next)'))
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
assert.ok(read(root+'Opening.java').includes('sealed=ms>='+spec.lockMs) && iosMark.includes('MarkLayer(time:min(time,'+spec.lockMs+')'))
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
  assert.ok(spec.lockMs<start && duration>0 && spec.flightEndMs<spec.launchMs,'pause before handoff')
  assert.ok(assembly.includes('handoffEase((time-'+start+')/'+duration+')') &&
    assembly.includes('float fly = full ? travel(ms) : repeatTravel(ms)') &&
    ios.includes('handoff((time-'+start+')/'+duration+')'), 'different handoff')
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
  const post = i.slice(i.indexOf('var messages = previous[window.first'),i.indexOf('let config = URLSessionConfiguration'))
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

// UI refactors must keep the selected message and the local capacity guard wired.
function historyWiring(activity, drawer, history, ios) {
  assert.ok(activity.includes('ChatBook.canContinue(history())') && !/history\(\)\.length\(\)\s*>=\s*80\b/.test(activity),'turn 41 blocked')
  assert.ok(activity.includes('transcript.canAppend()'), 'missing append bound')
  assert.ok(drawer.includes('actions.open(i,h.line)') && drawer.includes('book.toggleArchive(i)'),'lost search anchor')
  assert.ok(ios.includes('store.select(item,hit:row.line)') && ios.includes('HistoryMatch.rows('),'lost iOS search anchor')
  assert.ok(history.includes('item.messages.indices.reversed()') && !history.includes('.thought'),'metadata in results')
}
const lookup = read('ios/Porta/HistoryMatch.swift')
const drawerSource = read(root+'HistoryDrawer.java')
historyWiring(android,drawerSource,lookup,swift)
assert.throws(()=>historyWiring(android.replace('ChatBook.canContinue(history())','false'),drawerSource,lookup,swift),/turn 41/)
assert.throws(()=>historyWiring(android,drawerSource.replace('actions.open(i,h.line)','actions.open(i,-1)'),lookup,swift),/anchor/)
assert.throws(()=>historyWiring(android,drawerSource,lookup+'line.thought',swift),/metadata/)
console.log('PASS archive, multi-hit navigation and long-conversation wiring')

// 验证临时对话的两个写入出口，以及图片与备份的边界。静态检查不能代替设备数据复验。
function checkTemporary(activity, ios) {
  const persist = activity.slice(activity.indexOf('private void persist()'),activity.indexOf('private String get('))
  assert.match(persist,/if\(normal!=null\) return;[\s\S]*set\("active",position\);[\s\S]*vault\.enqueue/,'temporary Android write')
  assert.ok(activity.includes('normal=book; book=new ChatBook(new JSONObject())') &&
    activity.includes('if(normal==null) spaces.record(data)'),'temporary Android usage')
  const save = ios.slice(ios.indexOf('private func persist()'),ios.indexOf('func select('))
  assert.match(save,/guard !temporary else \{ return \}[\s\S]*remember\(\)[\s\S]*JSONEncoder/,'temporary iOS write')
  assert.ok(ios.includes('ordinary = snapshot()') && ios.includes('if !official && !temporary {') && ios.includes('activity.begin(temporary:temporary)'),'temporary iOS usage')
}
checkTemporary(android,store)
assert.ok(swift.includes('Home(first:$first).id(store.spaceID)') &&
  iosHome.includes('@Binding var first: Bool'),'space change repeats the intro')
assert.throws(()=>checkTemporary(android.replace('if(normal!=null) return;',''),store),/Android write/)
assert.throws(()=>checkTemporary(android,store.replaceAll('guard !temporary else { return }','')),/iOS write/)
const transfer = JSON.parse(read('shared/transfer.json'))
const fixture = read('android/src/test/ArchiveChecks.java')
assert.ok(fixture.includes(transfer.testOnly.file) && fixture.includes(transfer.testOnly.key))
function readFullSample(bytes) {
  const key=Buffer.from(transfer.testOnly.fullKey,'base64')
  const cipher=createDecipheriv('aes-256-gcm',key,bytes.subarray(6,18))
  assert.equal(bytes.subarray(0,6).toString(),transfer.fullArchive.magic)
  cipher.setAAD(Buffer.from(transfer.fullArchive.authenticatedData))
  cipher.setAuthTag(bytes.subarray(-16))
  return JSON.parse(Buffer.concat([cipher.update(bytes.subarray(18,-16)),cipher.final()]).toString('utf8'))
}
const sample=Buffer.from(transfer.testOnly.fullFile,'base64')
const snapshot=readFullSample(sample)
assert.equal(snapshot.scope,transfer.testOnly.scope)
assert.deepEqual(snapshot.chats[0].versions,[{selected:1,others:['初答','末答🌱']}])
sample[19]^=1
assert.throws(()=>readFullSample(sample))
for (const test of [fixture,read('ios/Tests/ReplyChecks.swift')]) {
  assert.ok(test.includes(transfer.testOnly.fullFile) && test.includes(transfer.testOnly.fullKey))
}
const javaArchive = read(root+'ChatArchive.java')
const swiftArchive = read('ios/Porta/ChatArchive.swift')
for(const code of [javaArchive,swiftArchive]) {
  assert.ok(code.includes(transfer.archive.magic) && code.replaceAll('_','').includes(String(transfer.archive.maxBytes)))
  for(const field of [...transfer.archive.chatFields,transfer.fullArchive.magic,transfer.fullArchive.extraChatField,
      ...transfer.fullArchive.answerFields]) assert.ok(code.includes(field))
}
for(const code of [relay,store]) assert.ok(code.includes('"image_url"'))
for(const code of [android,store]) assert.ok(code.includes(transfer.photo.historyMarker))
for(const path of [root+'PhotoData.java',root+'PhotoAttachment.java','ios/Porta/ChatPicture.swift']) {
  const code = read(path).replaceAll('_','')
  for(const limit of ['maxPixels','maxEdge','maxEncodedBytes']) assert.ok(code.includes(String(transfer.photo[limit])))
}
console.log('PASS temporary write guards, photo limits and encrypted archive contract')
function requestLog(java,ios) {
  for(const code of [java,ios]) {
    for (const field of ['completed','failed','interrupted','cancelled','possiblyBilled','knownTokens','reported'])
      assert.ok(code.includes(field),'request result '+field)
    assert.doesNotMatch(code,/"(?:content|authorization|api_key|reasoning_content|messages)"/i,'request content in activity')
  }
  assert.ok(java.includes('scope!=spaces.active') && java.includes('if(closed) return;') &&
    ios.includes('guard let snapshot = live?.snapshot()') && ios.includes('live = nil'),'late accounting')
}
const javaLog=read(root+'RequestLog.java'), iosLog=read('ios/Porta/RequestLog.swift')
requestLog(javaLog,iosLog)
assert.throws(()=>requestLog(javaLog.replace('if(closed) return;',''),iosLog),/late accounting/)
assert.throws(()=>requestLog(javaLog,iosLog+'"content"'),/request content/)
console.log('PASS request outcomes and usage isolation')

function verifyCore(actions,variants,ios,voice,imports) {
  assert.match(actions,/if\(queue\.running!=call\) return;[\s\S]*valid\(\);[\s\S]*versions\.complete/,'late regeneration')
  assert.ok(actions.includes('if(!temporary) spaces.record(data)') && actions.includes('if(queue.busy())'),'duplicate billing')
  assert.ok(variants.includes('ChatPlan.forChat(book,index,line-1,question') && variants.includes('preview(model).payload(stream,null)') &&
    ios.includes('before:line-1,prompt:question') && ios.includes('current.messages[window.first..<window.end]'),'regeneration includes descendants')
  assert.ok(variants.includes('if(needsPhoto)') && ios.includes('question.hasPrefix("[图片] ")'),'photo replay')
  assert.ok(ios.includes('target.space == spaceID') && ios.includes('current.messages[line] == original') &&
    ios.includes('service.key == original.key') && ios.includes('pending?.id == question.id'),'wrong regeneration scope')
  assert.ok(voice.includes('requiresOnDeviceRecognition = true') && voice.includes('supportsOnDeviceRecognition') &&
    voice.includes('didEnterBackgroundNotification') && voice.includes('removeTap'),'microphone lifecycle')
  assert.ok(imports.includes('inputs.result(request,status,data)') && imports.includes('field.isAttachedToWindow()') &&
    imports.includes('inputs.contains(preview.ticket,space:spaceID,chat:current.id)'),'stale excerpt')
  for (const text of [voice,read(root+'DraftInputs.java'),read('ios/Porta/DraftInputs.swift')]) {
    assert.doesNotMatch(text,/\b(?:send|regenerate|fetch)\s*\(|chat\/completions/,'input must not send')
  }
}
const core = [read(root+'AnswerActions.java'), read(root+'AnswerVersions.java'), store+read('ios/Porta/AnswerVersions.swift'),
  read('ios/Porta/VoiceDraft.swift'), read(root+'ChatFiles.java')+read(root+'DraftInputs.java')+store]
verifyCore(...core)
for(const [i,bad,error] of [[0,'queue.running!=call','late regeneration'],[1,'book,index,line-1,question','descendants'],
  [2,'service.key == original.key','wrong regeneration scope'],[3,'removeTap','microphone lifecycle'],
  [4,'field.isAttachedToWindow()','stale excerpt']]) {
  const changed = core.slice()
  changed[i] = changed[i].replaceAll(bad,'false')
  assert.throws(()=>verifyCore(...changed),new RegExp(error))
}
for (const key of ['NSMicrophoneUsageDescription','NSSpeechRecognitionUsageDescription'])
  assert.ok(read('ios/Porta/Info.plist').includes(key))
console.log('PASS regeneration scope, history boundaries, optional speech and draft-only imports')
