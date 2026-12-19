import React from 'react';
import { AppLink, Card, PageHeader } from '../ui';
import { ThemeControl } from '../theme';
export { AdminDashboardPage } from './dashboard';
export { AdminCategoriesPage, AdminSkillsPage } from './catalog';
export { AdminUsersPage, AdminUserDetailsPage, AdminExchangesPage, AdminSessionsPage, AdminAuditLogsPage } from './monitoring';
export { AdminReviewsPage, AdminReportsPage, AdminReportDetailsPage, AdminAnnouncementsPage } from './moderation';
export function AdminSettingsPage() {
  return <><PageHeader title="Admin settings" description="Personal appearance and account security."/>
    <Card><h2 className="mb-3 text-lg font-bold">Appearance</h2><ThemeControl/></Card>
    <Card className="mt-4"><h2 className="mb-3 text-lg font-bold">Account security</h2>
      <AppLink className="ui-link" to="/settings/password">Change password</AppLink></Card></>;
}

