"""AAOS已安装工程的端到端验收；先按Deployment_Guide导入test-assets。"""
import argparse, json, re, subprocess, time
from pathlib import Path
import xml.etree.ElementTree as ET

parser=argparse.ArgumentParser()
parser.add_argument('--adb',default=r'D:\and\platform-tools\adb.exe')
parser.add_argument('--serial',default='emulator-5556')
args=parser.parse_args()
root=Path(__file__).resolve().parents[1]
out=root/'reports'/'integration';out.mkdir(parents=True,exist_ok=True)
shots=root/'screenshots';shots.mkdir(exist_ok=True)
results=[]
def adb(*items):
    r=subprocess.run([args.adb,'-s',args.serial,*map(str,items)],capture_output=True,text=True,encoding='utf-8',errors='replace',timeout=20)
    return r.stdout+r.stderr
def sh(*items):return adb('shell',*items)
user=sh('am','get-current-user').strip()
def launch():
    sh('am','start','--user',user,'-n','com.example.automediaplayer/.ui.MainActivity');time.sleep(2)
def dump():
    sh('uiautomator','dump','/sdcard/localmusic-test-ui.xml')
    return ET.fromstring(sh('cat','/sdcard/localmusic-test-ui.xml'))
def button(name):
    # 此坐标表来自本项目1080x600 AAOS截图与已读取的UI层级。
    # 持续更新进度条的媒体界面无法满足旧uiautomator的长空闲等待。
    coords={'scan':(866,111),'passenger':(995,111),'rowTitle':(836,280),'mode':(480,432)}
    sh('input','tap',*coords[name])
def saved_mode():
    xml=sh('cat',f'/data/user/{user}/com.example.automediaplayer/shared_prefs/AutoMediaPlayerPrefs.xml')
    found=re.search(r'<string name="play_mode">(.*?)</string>',xml)
    return found.group(1) if found else None
def session():
    raw=sh('dumpsys','media_session')
    match=re.search(r'\n\s+LocalMusic com\.example\.automediaplayer/LocalMusic/',raw)
    part=raw[match.start():] if match else ''
    state=re.search(r'state=PlaybackState \{state=(\w+)\(\d+\), position=(\d+)',part)
    title=re.search(r'metadata:.*description=([^,\n]+)',part)
    return {'state':state.group(1) if state else None,'position':int(state.group(2)) if state else -1,'title':title.group(1) if title else None,'raw':part[:2200]}
def record(id,name,passed,actual):
    results.append({'id':id,'name':name,'status':'PASS' if passed else 'FAIL','actual':actual})
    (out/'device_results.json').write_text(json.dumps(results,ensure_ascii=False,indent=2),encoding='utf-8')
    print(id,name,'PASS' if passed else 'FAIL',flush=True)
def screenshot(name):
    sh('screencap','-d','4619827259835644672','-p','/sdcard/music-evidence.png')
    adb('pull','/sdcard/music-evidence.png',str(shots/name))
sh('settings','delete','global','overlay_display_devices')
launch();button('scan');time.sleep(1)
text=sh('logcat','-d','-s','LocalMusic:I')
record('INT-001','音乐扫描与短音频过滤','已找到 3 首本地音乐' in text,text[-1200:])
# 点击扫描所得的实际列表第一行。
button('rowTitle');time.sleep(1)
record('INT-002','点击歌曲播放',session()['state']=='PLAYING',session())
screenshot('01_main.png')
sh('input','keyevent','KEYCODE_MEDIA_PAUSE');time.sleep(.5)
record('INT-003','系统暂停媒体键',session()['state']=='PAUSED',session())
sh('input','keyevent','KEYCODE_MEDIA_PLAY');time.sleep(.5)
record('INT-004','系统播放媒体键',session()['state']=='PLAYING',session())
previous=session()['title'];sh('input','keyevent','KEYCODE_MEDIA_NEXT');time.sleep(.7)
record('INT-005','系统下一首媒体键',session()['title']!=previous,session())
sh('input','keyevent','KEYCODE_MEDIA_PREVIOUS');time.sleep(.7)
record('INT-006','系统上一首媒体键',session()['title']==previous,session())
sh('input','keyevent','KEYCODE_HOME');time.sleep(2)
record('INT-007','退后台持续播放',session()['state']=='PLAYING',session())
notification=sh('dumpsys','notification','--noredact')
record('INT-008','前台媒体通知','com.example.automediaplayer' in notification and 'MediaStyle' in notification,'通知记录含包名及MediaStyle' if 'MediaStyle' in notification else notification[-800:])
launch()
for i in range(3):
    if saved_mode()=='LOOP':break
    button('mode');time.sleep(1.3)
sh('input','swipe',48,320,230,320,700)
time.sleep(2)
before=session();sh('am','force-stop','--user',user,'com.example.automediaplayer');launch();time.sleep(1)
after=session()
for _ in range(16):
    if after['title']==before['title'] and after['state'] is not None:break
    time.sleep(.5);after=session()
mode=saved_mode()
record('INT-009','强杀后恢复歌曲进度模式',before['title']==after['title'] and abs(before['position']-after['position'])<6500 and mode=='LOOP',{'before':before,'after':after,'loopRestored':mode=='LOOP'})
screenshot('02_restored.png')
for gain,label,expected in [(2,'短暂焦点丢失','TRANSIENT'),(3,'导航式降音','CAN_DUCK'),(1,'永久焦点丢失','LOSS')]:
    sh('input','keyevent','KEYCODE_MEDIA_PLAY');time.sleep(.4)
    sh('am','start','--user',user,'-n','com.example.localmusic.scenario/.FocusActivity','--ei','gain',gain);time.sleep(1)
    lost=session()
    logs=sh('logcat','-d','-s','LocalMusic:I','FocusScenario:I')
    car_audio=sh('dumpsys','car_service','--services','CarAudioService') if gain==3 else ''
    sh('am','start','--user',user,'-n','com.example.localmusic.scenario/.FocusActivity','--ez','release','true');time.sleep(1)
    regained=session()
    if gain==3:
        # AAOS并行焦点由CarDucking在HAL音频总线降音，不保证向应用发送CAN_DUCK。
        proof=re.search(r'\*CarDucking\*[\s\S]{0,1100}',car_audio)
        proof=proof.group(0) if proof else ''
        (out/'navigation_car_ducking.txt').write_text(car_audio,encoding='utf-8')
        passed='Addresses to duck: bus0_media_out' in proof and lost['state']=='PLAYING' and regained['state']=='PLAYING'
        callback='AAOS CarDucking媒体总线降音'
    else:
        passed=expected in logs and lost['state']=='PAUSED' and regained['state']==('PAUSED' if gain==1 else 'PLAYING')
        callback=expected
    record('INT-01'+str(gain),label+'及释放恢复',passed,{'during':lost,'after':regained,'callback':callback})
    launch()
sh('input','keyevent','KEYCODE_MEDIA_PLAY')
sh('settings','put','global','overlay_display_devices','1280x720/160');time.sleep(1)
launch();button('passenger');time.sleep(2)
activities=sh('dumpsys','activity','activities')
record('INT-014','副驾屏跨显示器启动','PassengerActivity' in activities and len(re.findall('Display: mDisplayId=',activities))>=4,'PassengerActivity已启动，活动显示器数='+str(len(re.findall('Display: mDisplayId=',activities))))
screenshot('03_dual_screen.png')
(out/'system_logcat.txt').write_text(sh('logcat','-d','-s','LocalMusic:I','FocusScenario:I'),encoding='utf-8')
(out/'media_session.txt').write_text(sh('dumpsys','media_session'),encoding='utf-8')
(out/'activity_displays.txt').write_text(activities,encoding='utf-8')
print('RESULTS',sum(r['status']=='PASS' for r in results),'/',len(results),flush=True)
