import React, { useEffect, useState } from 'react';
import { adminGet, adminPost, adminPut, adminPatch } from '../api/admin';
import { Button, ErrorState, Input, Modal, PageHeader, Select, Textarea } from '../ui';
import { ActionFeedback, ConfirmationDialog, FilterToolbar, ListContent, StatusBadge, useAction, useAdminList } from './components';

function useCategories(enabled) {
  const [items, setItems] = useState([]), [error, setError] = useState('');
  useEffect(() => {
    if (!enabled) return;
    const c = new AbortController();
    (async () => {
      let result = [], page = 0, data;
      do {data = await adminGet('categories', {size:100, page:page++, sort:'name', direction:'ASC'}, c.signal);
        result.push(...data.content);} while (page < data.totalPages);
      if (!c.signal.aborted) setItems(result);
    })().catch(() => {if (!c.signal.aborted) setError('Unable to load active categories.');});
    return () => c.abort();
  }, [enabled]);
  return {items, error};
}
export function CatalogDialog({ item, skill, categories, action, close, save }) {
  const [name, setName] = useState(item?.name || ''), [description, setDescription] = useState(item?.description || '');
  const [categoryId, setCategoryId] = useState(item?.categoryId || '');
  return <Modal title={(item ? 'Edit ' : 'Create ') + (skill ? 'skill' : 'category')} onClose={close}>
    <form className="space-y-3" onSubmit={e => {e.preventDefault(); save({name:name.trim(), description:description.trim(),
      ...(skill ? {categoryId:Number(categoryId)} : {})});}}>
      <label className="block text-sm font-medium">Name<Input required maxLength={100} value={name} onChange={e => setName(e.target.value)}/></label>
      <label className="block text-sm font-medium">Description<Textarea required maxLength={1000} value={description} onChange={e => setDescription(e.target.value)}/></label>
      {skill && <label className="block text-sm font-medium">Active category<Select required value={categoryId} onChange={e => setCategoryId(e.target.value)}>
        <option value="">Select a category</option>{categories.filter(c => c.active).map(c => <option key={c.id} value={c.id}>{c.name}</option>)}</Select></label>}
      {action.error && <ErrorState>{action.error}</ErrorState>}
      <div className="flex gap-2"><Button disabled={action.busy || !name.trim() || !description.trim()} type="submit">Save</Button>
        <Button variant="secondary" type="button" onClick={close}>Cancel</Button></div>
    </form>
  </Modal>;
}
function CatalogPage({ skill = false }) {
  const resource = skill ? 'skills' : 'categories', list = useAdminList(resource), action = useAction(), cats = useCategories(skill);
  const [dialog, setDialog] = useState(null);
  const close = () => {setDialog(null); action.clear();};
  const open = (type, item) => {action.clear(); setDialog({type, item});};
  function save(data) {
    const id = dialog.item?.id;
    action.run(() => id ? adminPut(resource + '/' + id, data) : adminPost(resource, data), () => {setDialog(null); list.reload();});
  }
  function toggle() {
    const item = dialog.item;
    action.run(() => adminPatch(resource + '/' + item.id + '/status', {active:!item.active}), () => {setDialog(null); list.reload();});
  }
  const columns = [{key:'name'}, ...(skill ? [{key:'categoryName',title:'Category'}] : []), {key:'description'},
    {key:'active',title:'Status',render:r => <StatusBadge value={r.active ? 'ACTIVE' : 'INACTIVE'}/>},
    {key:skill ? 'usageCount' : 'skillCount',title:skill ? 'Assignments' : 'Skills'},
    {key:'actions',render:r => <div className="flex flex-wrap gap-2"><Button variant="secondary" onClick={() => open('edit',r)}>Edit</Button>
      <Button variant="secondary" onClick={() => open('status',r)}>{r.active ? 'Deactivate' : 'Activate'}</Button></div>}];
  return <><PageHeader title={skill ? 'Skill management' : 'Category management'} description="Manage catalog entries while preserving historical references."
    ><Button onClick={() => open('edit', null)}>Create {skill ? 'skill' : 'category'}</Button></PageHeader>
    <ActionFeedback action={action}/>
    <FilterToolbar filters={list.filters} update={list.update} search sorts={['createdAt','name','id']}
      options={[{key:'status',values:['ACTIVE','INACTIVE']}, ...(skill ? [{key:'category',title:'Category',values:cats.items.map(c => ({value:c.id,label:c.name}))}] : [])]}/>
    {cats.error && skill && <ErrorState>{cats.error}</ErrorState>}
    <ListContent list={list} columns={columns}/>
    {dialog?.type === 'edit' && <CatalogDialog item={dialog.item} skill={skill} categories={cats.items} action={action} close={close} save={save}/>}
    {dialog?.type === 'status' && <ConfirmationDialog title="Change catalog status" onClose={close} action={action} onConfirm={toggle}>
      {dialog.item.active ? 'Deactivate' : 'Activate'} {dialog.item.name}? Historical records will remain available.</ConfirmationDialog>}
  </>;
}
export const AdminCategoriesPage = () => <CatalogPage/>;
export const AdminSkillsPage = () => <CatalogPage skill/>;

