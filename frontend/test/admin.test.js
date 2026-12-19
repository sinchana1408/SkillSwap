import test, { before, after } from 'node:test';
import assert from 'node:assert/strict';
import React from 'react';
import { renderToStaticMarkup } from 'react-dom/server';
import { createServer } from 'vite';
import { isAdmin, adminEntries, adminActive } from '../src/admin/access.js';

let server, components, pages, catalog, moderation, monitoring;
before(async () => {
  server = await createServer({configFile:false, optimizeDeps:{noDiscovery:true,include:[]}, server:{middlewareMode:true,hmr:false}, appType:'custom'});
  components = await server.ssrLoadModule('/src/admin/components.jsx');
  pages = await server.ssrLoadModule('/src/admin/pages.jsx');
  catalog = await server.ssrLoadModule('/src/admin/catalog.jsx');
  moderation = await server.ssrLoadModule('/src/admin/moderation.jsx');
  monitoring = await server.ssrLoadModule('/src/admin/monitoring.jsx');
});
after(async () => {await server?.close();});
const render = (component, props) => renderToStaticMarkup(React.createElement(component, props));

test('administrator access and navigation require the role', () => {
  assert.equal(isAdmin(null), false);
  assert.equal(isAdmin({roles:['ROLE_USER']}), false);
  assert.equal(isAdmin({roles:['ROLE_ADMIN']}), true);
  assert.equal(new Set(adminEntries.map(([id]) => id)).size, adminEntries.length);
  assert.equal(adminActive('/admin/users/12','users'), true);
  assert.equal(adminActive('/admin/users/12',''), false);
});
test('analytics and tables render accessible data and empty states', () => {
  const chart = render(components.AnalyticsChart, {title:'Activity',data:[{label:'2030-01-01',count:3}]});
  assert.match(chart,/Data table/); assert.match(chart,/2030-01-01/); assert.match(chart,/role="img"/);
  assert.match(render(components.AnalyticsChart,{title:'Trend',trend:true,data:[{label:'2030-01-01',count:1}]}),/Trend chart/);
  assert.match(render(components.AnalyticsChart,{title:'Empty',data:[]}),/No activity/);
  const table = render(components.AdminDataTable,{columns:[{key:'name'}],rows:[{id:1,name:'<script>'}]});
  assert.match(table,/&lt;script&gt;/);
  assert.match(render(components.AdminDataTable,{columns:[],rows:[]}),/No records/);
});
test('filters, status badges and statistic cards render', () => {
  const filters = render(components.FilterToolbar,{filters:{status:'ACTIVE'},update:()=>{},search:true,dates:true,
    sorts:['createdAt','name'],options:[{key:'status',values:['ACTIVE','INACTIVE']}]});
  for (const text of ['Search','Until','Sort','ACTIVE']) assert.ok(filters.includes(text));
  assert.match(render(components.StatisticsCard,{title:'Accounts',value:42}),/42/);
  assert.match(render(components.StatusBadge,{value:'UNDER_REVIEW'}),/UNDER REVIEW/);
});
test('administrative pages show loading states before API responses', () => {
  for (const name of ['AdminDashboardPage','AdminUsersPage','AdminCategoriesPage','AdminSkillsPage',
    'AdminExchangesPage','AdminSessionsPage','AdminReviewsPage','AdminReportsPage','AdminAnnouncementsPage','AdminAuditLogsPage']) {
    assert.match(render(pages[name]),/Loading/,name);
  }
});
test('catalog and announcement dialogs validate input and show errors', () => {
  const skill = render(catalog.CatalogDialog,{skill:true,categories:[{id:1,name:'Active',active:true},
    {id:2,name:'Inactive',active:false}],action:{error:'Duplicate name'},close:()=>{},save:()=>{}});
  for (const text of ['Create skill','Active category','Duplicate name','required','disabled']) assert.ok(skill.includes(text));
  assert.doesNotMatch(skill,/Inactive/);
  const draft = render(moderation.AnnouncementDialog,{action:{},close:()=>{},save:()=>{}});
  for (const text of ['Create announcement draft','Audience','UTC','Save draft','required']) assert.ok(draft.includes(text));
});
test('moderation and confirmation dialogs require a reason or explicit confirmation', () => {
  const dialog = render(components.ModerationDialog,{title:'Hide review',action:{},onClose:()=>{},onSubmit:()=>{},
    actionOptions:['NO_ACTION','HIDE_REVIEW']});
  for (const text of ['Hide review','Reason','HIDE REVIEW','required','disabled']) assert.ok(dialog.includes(text));
  const confirm = render(components.ConfirmationDialog,{title:'Archive',action:{error:'Try again'},onClose:()=>{},onConfirm:()=>{},children:'Archive notice?'});
  for (const text of ['Archive notice?','Confirm','Try again']) assert.ok(confirm.includes(text));
});
test('audit table escapes content and renders read-only records', () => {
  const html = render(monitoring.AuditLogTable,{list:{data:{content:[{id:1,actionType:'REPORT_RESOLVED',reason:'<script>'}],
    totalPages:1,number:0},setPage:()=>{}}});
  assert.match(html,/REPORT_RESOLVED/); assert.match(html,/&lt;script&gt;/); assert.doesNotMatch(html,/>Delete</);
});

