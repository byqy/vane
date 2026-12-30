import { createRouter, createWebHistory } from 'vue-router'
import { tokenStore, http } from '@vane/shared'
import { useAuthStore } from './stores/auth'
import { createAuthGuard } from './router-guard'
import LoginView from './views/LoginView.vue'
import ChangePasswordView from './views/ChangePasswordView.vue'
import ForbiddenView from './views/ForbiddenView.vue'
import LayoutView from './views/LayoutView.vue'
import UsersView from './views/UsersView.vue'
import NoticesView from './views/NoticesView.vue'
import RolesView from './views/RolesView.vue'
import DeptsView from './views/DeptsView.vue'
import OperLogsView from './views/OperLogsView.vue'
import LoginLogsView from './views/LoginLogsView.vue'
import ConfigsView from './views/ConfigsView.vue'
import DictsView from './views/DictsView.vue'
import PagesView from './views/PagesView.vue'
import JobsView from './views/JobsView.vue'
import NavsView from './views/NavsView.vue'
import BannersView from './views/BannersView.vue'
import PermissionsView from './views/PermissionsView.vue'
import HealthView from './views/HealthView.vue'
import FilesView from './views/FilesView.vue'
import MailView from './views/MailView.vue'
import PlaceholderView from './views/PlaceholderView.vue'
import SmsView from './views/SmsView.vue'
import SerialRulesView from './views/SerialRulesView.vue'

export const router = createRouter({
  history: createWebHistory('/admin/'),
  routes: [
    { path: '/login', name: 'login', component: LoginView, meta: { public: true } },
    { path: '/change-password', name: 'changePassword', component: ChangePasswordView },
    {
      path: '/',
      component: LayoutView,
      children: [
        { path: '', redirect: () => {
          const first = useAuthStore().menus.find((m) => m.path && m.path.startsWith('/'))
          return first?.path ?? '/system/user'
        } },
        { path: '403', name: 'forbidden', component: ForbiddenView },
        { path: 'system/user', name: 'users', component: UsersView, meta: { permission: 'system:user' } },
        { path: 'system/role', name: 'roles', component: RolesView, meta: { permission: 'system:role' } },
        { path: 'system/dept', name: 'depts', component: DeptsView, meta: { permission: 'system:dept' } },
        { path: 'system/config', name: 'configs', component: ConfigsView, meta: { permission: 'system:config' } },
        { path: 'system/dict', name: 'dicts', component: DictsView, meta: { permission: 'system:dict' } },
        { path: 'system/serial', name: 'serials', component: SerialRulesView, meta: { permission: 'system:serial' } },
        { path: 'audit/oper-log', name: 'operLogs', component: OperLogsView, meta: { permission: 'audit:oper-log' } },
        { path: 'audit/login-log', name: 'loginLogs', component: LoginLogsView, meta: { permission: 'audit:login-log' } },
        { path: 'content/notice', name: 'notices', component: NoticesView, meta: { permission: 'content:notice' } },
        { path: 'content/page', name: 'pages', component: PagesView, meta: { permission: 'content:page' } },
        {
          path: 'content/article',
          name: 'articles',
          component: () => import('./views/ArticlesView.vue'),
          meta: { permission: 'content:article' }
        },
        {
          path: 'content/category',
          name: 'categories',
          component: () => import('./views/CategoriesView.vue'),
          meta: { permission: 'content:category' }
        },
        {
          path: 'content/tag',
          name: 'tags',
          component: () => import('./views/TagsView.vue'),
          meta: { permission: 'content:tag' }
        },
        {
          path: 'content/products',
          name: 'product',
          component: () => import('./views/ProductView.vue'),
          meta: { permission: 'content:product' }
        },
        { path: 'content/nav', name: 'navs', component: NavsView, meta: { permission: 'content:nav' } },
        { path: 'content/banner', name: 'banners', component: BannersView, meta: { permission: 'content:banner' } },
        { path: 'system/permission', name: 'permissions', component: PermissionsView, meta: { permission: 'system:permission' } },
        { path: 'ops/job', name: 'jobs', component: JobsView, meta: { permission: 'ops:job' } },
        { path: 'ops/file', name: 'files', component: FilesView, meta: { permission: 'ops:file' } },
        { path: 'ops/health', name: 'health', component: HealthView, meta: { permission: 'ops:health' } },
        { path: 'ops/mail', name: 'mail', component: MailView, meta: { permission: 'ops:mail' } },
        { path: 'ops/sms', name: 'sms', component: SmsView, meta: { permission: 'ops:sms' } },
        { path: ':pathMatch(.*)*', component: PlaceholderView }
      ]
    }
  ]
})

const guard = createAuthGuard({
  tokenStore,
  refresh: async () => {
    const { data } = await http.post('/auth/refresh')
    return data.accessToken
  },
  getMe: () => useAuthStore().me,
  loadMe: () => useAuthStore().loadMe()
})

router.beforeEach(guard)
