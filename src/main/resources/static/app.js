'use strict';
const $ = id => document.getElementById(id);
const text = value => String(value).replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;').replaceAll('"','&quot;');
let selected, active, page = 1, rosterPage = 1, student, students = [], timer, revision = 0;
let filters = new URLSearchParams();
const path = id => '/api/activities/' + id;
function toast(message) {
  clearTimeout(timer);
  $('toast').textContent = message;
  $('toast').hidden = false;
  timer = setTimeout(() => $('toast').hidden = true, 3200);
}
async function api(url, method = 'GET', body) {
  const res = await fetch(url, {
    method, headers: {'Content-Type':'application/json'}, body:JSON.stringify(body)
  });
  if (method !== 'GET') $('request').textContent = method + ' ' + url + '  →  ' + res.status;
  if (res.status === 204) return;
  const data = await res.json();
  if (!res.ok) throw Error(data.message || '请求失败，请刷新后重试');
  return data;
}
function pill(a) {
  if (a.status === 'CLOSED') return '<span class="pill off">已关闭</span>';
  return a.remaining ? '<span class="pill">报名中</span>' : '<span class="pill full">已满员</span>';
}
function pager(el, data, change) {
  const end = Math.max(1,Math.ceil(data.total / data.size));
  el.innerHTML = '<button>上一页</button><span>' + data.page + ' / ' + end + '</span><button>下一页</button>';
  el.firstChild.disabled = data.page === 1;
  el.lastChild.disabled = data.page >= end;
  el.firstChild.onclick = () => change(data.page - 1);
  el.lastChild.onclick = () => change(data.page + 1);
}
async function loadStudents() {
  let p = 1, list = [], data;
  do {
    data = await api('/api/students?size=100&page=' + p++);
    list = list.concat(data.records);
  } while (data.records.length && list.length < data.total);
  students = list;
}
async function refresh() {
  const rev = ++revision;
  const result = await api('/api/activities?size=6&page=' + page + '&' + filters);
  if(rev !== revision) return;
  if(!result.records.length && page > 1) { page--; return refresh(); }
  $('count').textContent = result.total;
  active = result.records.find(a => a.id === selected) || result.records[0];
  selected = active?.id;
  $('activities').innerHTML = result.records.map(a =>
    '<button class="event ' + (a.id === selected ? 'active' : '') + '" data-id="' + a.id + '"><div><strong>' +
    text(a.title) + '</strong><span class="meta">' + text(a.category) + ' · ' + text(a.location) +
    '</span></div><div>' + pill(a) + '<br><span>' + (a.capacity-a.remaining) + ' / ' + a.capacity + ' 人</span></div></button>'
  ).join('') || '<p class="empty">没有匹配的活动</p>';
  pager($('pages'), result, p => { page=p; selected=null; rosterPage=1; refresh().catch(showError); });
  $('detail').innerHTML = '<p class="empty">' + (active ? '正在加载名单…' : '创建活动或更改筛选条件') + '</p>';
  if (!active) return;
  const a = active, url = path(a.id);
  const [stats, list] = await Promise.all([
    api(url + '/stats'), api(url + '/registrations?size=5&page=' + rosterPage)
  ]);
  if(rev !== revision) return;
  if(!list.records.length && rosterPage > 1) { rosterPage--; return refresh(); }
  $('detail').innerHTML =
    '<div class="bar">' + pill(a) + '<div class="actions"><button id="edit">编辑</button><button id="remove" class="danger">删除</button></div></div>'+
    '<h3>' + text(a.title) + '</h3><div class="muted">' + text(a.category) + ' · ' + text(a.location) + ' · 活动 #' + a.id + '</div>' +
    '<div class="quota"><div class="bar"><span><b>' + stats.registered + '</b> / ' + stats.capacity +
    ' 人已报名</span><span>剩余 ' + stats.remaining + ' 席</span></div><progress max="' + stats.capacity + '" value="' + stats.registered + '"></progress></div>' +
    '<form id="signup" class="flex"><select id="student" aria-label="选择学生" required>' +
    (students.map(s => '<option value="' + s.id + '">' + text(s.name) + ' · ' + text(s.studentNo) + '</option>').join('') ||
    '<option value="">请先添加学生</option>') + '</select><button class="primary" ' +
    (!students.length || !stats.remaining || a.status !== 'OPEN' ? 'disabled' : '') + '>确认报名</button></form>' +
    '<div class="bar"><h2>报名名单</h2><button id="reload" class="link">刷新名单</button></div>' +
    (list.records.map(m => '<div class="person"><div>' + text(m.name) + '<span class="muted">' + text(m.studentNo) +
    '</span></div><button class="link danger" data-student="' + m.studentId + '">取消报名</button></div>').join('') ||
    '<p class="empty">还没有同学报名</p>') + '<div class="pager" id="rosterPages"></div>';
  if (student) $('student').value = student;
  else if (list.total === list.records.length) {
    const free = students.find(s => !list.records.some(m => m.studentId === s.id));
    if (free) $('student').value = free.id;
  }
  $('student').onchange = e => student = e.target.value;
  $('edit').onclick = () => editor('edit', a);
  $('remove').onclick = () => { if(confirm('确认删除这场活动？')) mutate(url, 'DELETE', null, '已删除活动'); };
  $('signup').onsubmit = e => {
    e.preventDefault();
    student = $('student').value;
    mutate(url+'/registrations','POST',{studentId:Number(student)},'报名成功');
  };
  $('reload').onclick = () => loadStudents().then(refresh).catch(showError);
  document.querySelectorAll('[data-student]').forEach(btn => btn.onclick = () => {
    if(confirm('确认取消该同学的报名？')) mutate(url+'/registrations/'+btn.dataset.student,'DELETE',null,'已取消报名');
  });
  pager($('rosterPages'),list,p => {rosterPage=p; refresh().catch(showError);});
}
function showError(e) { toast(e.message); }
async function mutate(url, method, body, message) {
  try {
    await api(url, method, body || undefined);
    rosterPage = 1;
    toast(message);
  } catch(e) {showError(e);}
  refresh().catch(showError);
}
function reset() {
  filters = new URLSearchParams();
  $('filters').reset();
  selected = null;
  page = rosterPage = 1;
}
$('filters').onsubmit = e => {
  e.preventDefault();
  filters = new URLSearchParams(new FormData(e.target));
  if(!filters.get('status')) filters.delete('status');
  page = rosterPage = 1; selected = null;
  refresh().catch(showError);
};
$('clear').onclick = () => {reset();refresh().catch(showError);};
$('activities').onclick = e => {
  const btn = e.target.closest('[data-id]');
  if(!btn) return;
  selected = Number(btn.dataset.id); rosterPage = 1;
  refresh().catch(showError);
};
function editor(mode, a = {}) {
  const addingStudent = mode === 'student', editing = mode === 'edit';
  $('editor').querySelector('h2').textContent = addingStudent ? '添加学生' : editing ? '编辑活动' : '创建活动';
  $('formError').textContent = '';
  $('fields').innerHTML = addingStudent ?
    '<label>学号<input name="studentNo" maxlength="24" required placeholder="如 20241009"></label><label>姓名<input name="name" required maxlength="40"></label>' :
    '<label>活动名称<input name="title" required maxlength="80"></label><label>分类<input name="category" list="types" required maxlength="24"></label>' +
    '<label>地点<input name="location" required maxlength="80"></label><label>总名额<input type="number" name="capacity" min="1" max="100000" value="20" required></label>' +
    '<label>报名状态<select name="status"><option value="OPEN">开放</option><option value="CLOSED">已关闭</option></select></label>';
  for (const field of $('editor').elements) if (field.name && editing) field.value = a[field.name];
  $('modal').showModal();
  $('editor').onsubmit = async e => {
    e.preventDefault();
    const data = Object.fromEntries(new FormData(e.target));
    if(!addingStudent) data.capacity = Number(data.capacity);
    const save = $('editor').querySelector('.save');
    save.disabled = true;
    try {
      const result = await api(addingStudent ? '/api/students' : editing ? path(a.id) : '/api/activities', editing ? 'PUT' : 'POST', data);
      $('modal').close();
      if(addingStudent) { student = result.id; await loadStudents(); }
      else if(!editing) { reset(); selected = result.id; }
      toast('保存成功');
      await refresh();
    } catch(e) { if($('modal').open) $('formError').textContent=e.message; else showError(e); }
    finally {save.disabled=false;}
  };
}
$('newStudent').onclick = () => editor('student');
$('newActivity').onclick = () => editor('create');
$('close').onclick = () => $('modal').close();
loadStudents().then(refresh).catch(showError);
