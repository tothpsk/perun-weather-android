from pathlib import Path

p = Path('app/src/main/assets/map/events_map.html')
s = p.read_text(encoding='utf-8')
old = "if(q.icon)l.insertAdjacentHTML('beforeend',iconSvg(q.icon,q.c));"
new = "if(q.icon){l.insertAdjacentHTML('beforeend',iconSvg(q.icon,q.c));if(String(q.id).startsWith('D:'))l.firstElementChild.style.transform='translateY(-1px)'}"
assert s.count(old) == 1
s = s.replace(old, new)
old = "  let when=tpTime(p.t);"
new = """  let when=trackPopupTime(p.t);"""
assert s.count(old) == 1
s = s.replace(old, new)
anchor = 'function tpCat(w)'
assert s.count(anchor) == 1
s = s.replace(anchor, '''function trackPopupTime(sec){
  const {lang,tz}=S.labels||{},english=/^en(?:-|$)/i.test(lang||'');
  const key='popup|'+(lang||'')+'|'+(tz||'');
  try {
    const fmt=Fmt[key]||(Fmt[key]=new Intl.DateTimeFormat(lang||undefined,{timeZone:tz||undefined,day:'numeric',month:english?'short':'numeric',hour:'2-digit',minute:'2-digit',hourCycle:'h23'}));
    const parts=Object.fromEntries(fmt.formatToParts(new Date(sec*1000)).map(p=>[p.type,p.value]));
    const date=english?parts.day+' '+parts.month:parts.day+'. '+parts.month+'.';
    return date+' '+parts.hour+':'+parts.minute;
  } catch(e){return tpTime(sec)}
}
'''+anchor)
p.write_text(s, encoding='utf-8')
