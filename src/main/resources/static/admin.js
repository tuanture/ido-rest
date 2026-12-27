'use strict';
const $ = id => document.getElementById(id);
let db = JSON.parse($('snapshot').textContent), busy=false, timer;
const esc = v => String(v ?? '').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const types = {RETRAINING:'Профессиональная переподготовка',ADVANCED:'Повышение квалификации',GENERAL:'Дополнительная общеобразовательная программа'};
const kinds = {ADMIT:'Зачисление',EXPEL:'Отчисление',LEAVE:'Академический отпуск',RETURN:'Выход из отпуска',ISSUE:'Выдача документа'};
const states = {PENDING:'Ожидает зачисления',ACTIVE:'Обучается',ON_LEAVE:'В отпуске',EXPELLED:'Отчислен'};
const title = {home:'Обзор',program:'Программы',group:'Учебные группы',student:'Слушатели',enrollment:'Записи на обучение',contract:'Договоры',order:'Приказы',document:'Документы',item:'Состав приказа'};
const noun = {program:'программу',group:'группу',student:'слушателя',enrollment:'запись',contract:'договор',order:'приказ',document:'документ',item:'слушателя'};
const paths = ['M3 11L12 3L21 11V21H15V14H9V21H3Z','M3 5Q8 3 12 6Q16 3 21 5V20Q16 18 12 21Q8 18 3 20Z M12 6V21','M2 5H10L13 8H22V20H2Z','M8 11A4 4 0 1 1 8.1 11 M1 21V19Q8 10 15 19V21 M16 5Q23 9 16 13 M18 16L22 20','M5 4H19V21H5Z M9 2H15V6H9Z M9 11H15 M9 16H13','M5 3H14L19 8V21H5Z M14 3V8H19 M9 12H15 M9 16H13','M4 20H20 M7 16H17L15 10Q19 3 12 3Q5 3 9 10Z','M3 4H21V17H3Z M7 8H17 M8 12H11 M14 14V22L17 20L20 22V14'];
$('nav').innerHTML=Object.keys(title).slice(0,8).map((k,i)=>(i===1?'<small>Учебный процесс</small>':i===5?'<small>Документооборот</small>':'')+
 '<a href="#'+k+'"><svg viewBox="0 0 24 24"><path d="'+paths[i]+'"/></svg>'+title[k]+'</a>').join('');
const get=(k,id)=>db[k].find(r=>r.id===Number(id));
const date=v=>v?v.split('-').reverse().join('.'):'—';
const money=v=>Number(v).toLocaleString('ru-RU')+' ₽';
const badge=(s,c='')=>'<span class="tag '+c+'">'+esc(s)+'</span>';
const link=(k,r,s)=>'<a href="#'+k+'/'+r.id+'">'+esc(s)+'</a>';
const student=s=>link('student',s,s.fullName);
const act=(op,k,id,label,cls='')=>'<button class="'+cls+'" data-op="'+op+'" data-key="'+k+'" data-id="'+(id||0)+'">'+label+'</button>';
const issued=()=>db.document.filter(d=>d.orderItem.order.posted && d.orderItem.order.kind==='ISSUE');
const entries=g=>db.enrollment.filter(e=>e.group.id===g.id);
const items=o=>db.item.filter(i=>i.order.id===o.id);
const docFor=i=>db.document.find(d=>d.orderItem.id===i.id);
const locked=(k,r)=>k==='order'&&r.posted || k==='enrollment'&&r.status!=='PENDING' || k==='item'&&r.order.posted || k==='document'&&r.orderItem.order.posted;
const columns={
 program:['Название|Вид программы|Часы|Стоимость',r=>[esc(r.title),types[r.kind],r.hours,money(r.price)]],
 group:['Группа|Программа|Период|Занято мест',r=>[link('group',r,r.code),esc(r.program.title),date(r.startDate)+' — '+date(r.endDate),entries(r).filter(e=>['ACTIVE','ON_LEAVE'].includes(e.status)).length+' / '+r.capacity]],
 student:['ФИО|Дата рождения|Телефон|Электронная почта',r=>[student(r),date(r.birthDate),esc(r.phone),esc(r.email)]],
 enrollment:['Слушатель|Группа|Дата записи|Статус',r=>[student(r.student),link('group',r.group,r.group.code),date(r.enrolledOn),badge(states[r.status],r.status)]],
 contract:['Номер|Дата|Слушатель|Группа|Плательщик|Сумма',r=>[esc(r.number),date(r.signedOn),student(r.enrollment.student),esc(r.enrollment.group.code),esc(r.payerName),money(r.amount)]],
 order:['Номер|Дата|Вид приказа|Группа|Статус',r=>[link('order',r,r.number),date(r.issuedOn),kinds[r.kind],esc(r.group.code),r.posted?badge('Проведён','ACTIVE'):badge('Черновик','PENDING')]],
 item:['Слушатель|Статус|Сведения',i=>{const d=docFor(i);return [student(i.enrollment.student),badge(states[i.enrollment.status],i.enrollment.status),
 i.order.kind==='ISSUE'?(d?esc(d.registrationNumber)+(i.order.posted?'':act('edit','document',d.id,'Изменить')+act('delete','document',d.id,'Удалить','danger')):act('newdoc','item',i.id,'Заполнить документ')):
 i.leaveStart?date(i.leaveStart)+' — '+date(i.leaveEnd):date(i.returnDate)]}],
 document:['Рег. номер|Документ|Серия и номер|Слушатель|Группа|Приказ|Выдан',d=>[esc(d.registrationNumber),esc(d.kind),esc((d.series||'')+' '+d.number),student(d.orderItem.enrollment.student),esc(d.orderItem.group.code),link('order',d.orderItem.order,d.orderItem.order.number),date(d.issuedOn)]]
};
function table(k,rows,actions=true){
 const [head,cells]=columns[k];
 return '<div class="scroll"><table><thead><tr>'+head.split('|').map(h=>'<th>'+h+'</th>').join('')+(actions?'<th></th>':'')+'</tr></thead><tbody>'+
 rows.map(r=>'<tr>'+cells(r).map(x=>'<td>'+x+'</td>').join('')+(actions?'<td class="buttons">'+
 (k==='order'?link(k,r,'Открыть'):'')+(!locked(k,r)?act('edit',k,r.id,'Изменить')+act('delete',k,r.id,'Удалить','danger'):'')+'</td>':'')+'</tr>').join('')+
 '</tbody></table><p class="empty" '+(rows.length?'hidden':'')+'>Нет записей</p></div>';
}
const block=(heading,content)=>'<section><h2>'+esc(heading)+'</h2>'+content+'</section>';
const route=()=>location.hash.slice(1).split('/');
function render(){
 let [k,id]=route();
 if(!Object.hasOwn(db,k)||k==='item') k='home';
 const r=id&&get(k,id);
 document.querySelectorAll('nav a').forEach(a=>a.classList.toggle('active',a.hash==='#'+k));
 const header=(name,action='')=>'<div class="top"><h1>'+esc(name)+'</h1>'+action+'</div>';
 let html='';
 if(k==='home'){
 html=header('Обзор учебного процесса')+'<div class="stats">'+['student','group','contract','document'].map(key=>'<a href="#'+key+'">'+title[key]+'<b>'+(key==='document'?issued():db[key]).length+'</b></a>').join('')+'</div>'+
 block('Последние приказы',table('order',db.order.slice(-5).reverse(),false))+block('Программы',table('program',db.program.slice(0,5),false));
 }else if(r&&['student','group','order'].includes(k)){
 html='<a href="#'+k+'">← '+title[k]+'</a>';
 if(k==='student'){
 const mine=e=>e.student.id===r.id;
 html+=header(r.fullName,act('edit',k,r.id,'Изменить','primary'))+'<p>'+[date(r.birthDate),esc(r.phone),esc(r.email)].filter(Boolean).join(' · ')+'</p>'+
 block('Обучение',table('enrollment',db.enrollment.filter(mine),false))+
 block('Договоры',table('contract',db.contract.filter(c=>mine(c.enrollment)),false))+
 block('Приказы',table('order',db.item.filter(i=>mine(i.enrollment)).map(i=>i.order),false))+
 block('Документы',table('document',issued().filter(d=>mine(d.orderItem.enrollment)),false));
 }else if(k==='group'){
 html+=header(r.code+' · '+r.program.title,act('newentry',k,r.id,'Добавить запись','primary'))+block('Состав группы',table('enrollment',entries(r)));
 }else{
 html+=header('Приказ № '+r.number,r.posted?badge('Проведён','ACTIVE'):act('post',k,r.id,'Провести приказ','primary'))+
 '<p>'+kinds[r.kind]+' · '+date(r.issuedOn)+' · '+link('group',r.group,r.group.code)+'</p><p>'+esc(r.reason)+'</p>'+
 (r.posted?'':act('newline',k,r.id,'＋ Добавить слушателя','outline'))+block('Состав приказа',table('item',items(r),!r.posted));
 }
 }else{
 const rows=k==='document'?issued():db[k];
 html=header(k==='document'?'Выданные документы':title[k],k==='document'?'<a href="#order">Перейти к приказам →</a>':act('edit',k,0,'＋ Добавить '+noun[k],'primary'))+
 '<section><div class="tools"><input type="search" id="search" placeholder="Поиск по таблице" aria-label="Поиск"/><span id="count">Всего: '+rows.length+'</span></div>'+table(k,rows.slice().reverse(),k!=='document')+'</section>';
 }
 $('main').innerHTML=html;
 if($('search')) $('search').oninput=e=>{
 let n=0;document.querySelectorAll('tbody tr').forEach(tr=>{tr.hidden=!tr.textContent.toLowerCase().includes(e.target.value.toLowerCase().trim());if(!tr.hidden)n++});
 $('count').textContent='Найдено '+n;document.querySelector('.empty').hidden=!!n;
 };
}

const fields={
 program:[['title','Название'],['kind','Вид',types],['hours','Часы','number'],['price','Стоимость, ₽','money']],
 group:[['code','Код группы'],['program','Программа','@program'],['startDate','Начало','date'],['endDate','Окончание','date'],['capacity','Количество мест','number']],
 student:[['fullName','ФИО'],['birthDate','Дата рождения','date'],['phone','Телефон','tel',true],['email','Электронная почта','email',true]],
 enrollment:[['student','Слушатель','@student'],['group','Группа','@group'],['enrolledOn','Дата записи','date']],
 contract:[['number','Номер'],['signedOn','Дата договора','date'],['enrollment','Запись на обучение','@enrollment'],['payerName','ФИО плательщика'],['amount','Сумма, ₽','money']],
 order:[['number','Номер'],['issuedOn','Дата приказа','date'],['kind','Вид приказа',kinds],['group','Группа','@group'],['reason','Основание','text',true]],
 document:[['kind','Вид документа'],['series','Серия','text',true],['number','Номер'],['registrationNumber','Регистрационный номер'],['issuedOn','Дата выдачи','date']]
};
function options(key,order,r){
 let rows=db[key];
 if(order) rows=entries(order.group).filter(e=>e.id===r.enrollment?.id||!items(order).some(i=>i.enrollment.id===e.id));
 return Object.fromEntries(rows.map(x=>[x.id,x.title||x.code||x.fullName||x.student.fullName+' · '+x.group.code]));
}
function field([key,label,t='text',optional],r,order){
 const value=r[key]?.id??r[key]??'';
 const attrs=' name="'+key+'" '+(optional?'':'required');
 let control;
 if(typeof t==='object'||t.startsWith('@')){
 const choices=typeof t==='object'?t:options(t.slice(1),order,r);
 control='<select'+attrs+'><option value="">Выберите…</option>'+Object.entries(choices).map(([v,s])=>'<option value="'+v+'" '+(String(value)===v?'selected':'')+'>'+esc(s)+'</option>').join('')+'</select>';
 }else control='<input'+attrs+' type="'+(t==='money'?'number':t)+'" '+(t==='money'?'min="0" step="0.01"':t==='number'?'min="1"':'')+' value="'+esc(value)+'">';
 return '<label>'+label+control+'</label>';
}
function show(k,r){
 const order=k==='item'?r.order:null;
 let formFields=fields[k];
 if(order){
 formFields=[['enrollment','Слушатель этой группы','@enrollment']];
 if(order.kind==='LEAVE')formFields.push(['leaveStart','Начало отпуска','date'],['leaveEnd','Окончание','date']);
 if(order.kind==='RETURN')formFields.push(['returnDate','Дата выхода','date']);
 }
 const form=$('edit');
 document.body.append($('notice'));
 $('notice').textContent='';
 form.innerHTML='<h2>'+(r.id?'Изменить ':'Добавить ')+noun[k]+'</h2>'+formFields.map(f=>field(f,r,order)).join('')+
 '<div class="foot"><button type="button" id="cancel">Отмена</button><button class="primary">Сохранить</button></div>';
 $('cancel').onclick=()=>$('modal').close();
 if(k==='contract') form.elements.enrollment.onchange=e=>{
 const x=get('enrollment',e.target.value);
 if(x){form.elements.payerName.value=x.student.fullName;form.elements.amount.value=x.group.program.price}
 };
 form.onsubmit=e=>{
 e.preventDefault();
 const obj={id:r.id};
 if(order)obj.order={id:order.id};
 if(k==='document')obj.orderItem={id:r.orderItem.id};
 for(const [name,,type] of formFields){
 const val=form.elements[name].value.trim();
 obj[name]=String(type).startsWith('@')?{id:Number(val)}:['money','number'].includes(type)?Number(val):val||null;
 }
 send('save',k,obj);
 };
 $('modal').showModal();
}
$('main').onclick=e=>{
 const b=e.target.closest('button[data-op]');
 if(!b||busy)return;
 const {key:k,id,op}=b.dataset,r=get(k,id);
 if(op==='edit')show(k,r||{});
 if(op==='newentry')show('enrollment',{group:r});
 if(op==='newline')show('item',{order:r});
 if(op==='newdoc')show('document',{orderItem:r,issuedOn:r.order.issuedOn});
 if(op==='delete'&&confirm('Удалить запись? Восстановить её через панель будет нельзя.'))send(op,k,id);
 if(op==='post'&&confirm('Провести приказ № '+r.number+'? После этого редактирование будет закрыто.'))send(op,k,id);
};
function notice(message){
 const n=$('notice');
 ($('modal').open?$('modal'):document.body).append(n);
 n.textContent=message;
 clearTimeout(timer);
 timer=setTimeout(()=>n.textContent='',5500);
}
async function send(op, section, value) {
 if (busy) return;
 busy = true;
 try {
  let url = 'records/' + section;
  const options = {method: 'POST'};
  if (op === 'save') {
  options.headers = {'Content-Type': 'application/json', 'Accept': 'application/json'};
   options.body = JSON.stringify(value);
  } else if (op === 'delete') {
   url += '/' + value;
   options.method = 'DELETE';
  } else {
   url = 'orders/' + value + '/post';
  }
  const response = await fetch(url, options);
  const result = await response.json();
  if (!response.ok) {
   notice(result.error || 'Операцию выполнить не удалось. Обновите страницу.');
   return;
  }
  db = result.records;
  $('modal').close();
  if (op === 'save' && section === 'order') location.hash = 'order/' + result.savedId;
  render();
  notice(op === 'post' ? 'Приказ проведён' : op === 'delete' ? 'Запись удалена' : 'Изменения сохранены');
 } catch (error) {
  notice('Ошибка связи с сервером. Обновите страницу.');
 } finally {
  busy = false;
 }
}
window.onhashchange=()=>{$('modal').close();render();window.scrollTo(0,0)};
render();
