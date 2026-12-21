import { createRouter, createWebHistory } from 'vue-router'
import JobsView from '@/views/JobsView.vue'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    { path: '/', redirect: '/jobs' },
    // Filter und Seite stehen in der URL (?query=java&page=2): Zurück-Taste und Lesezeichen funktionieren
    { path: '/jobs', name: 'jobs', component: JobsView, meta: { title: 'Stellen' } },
    {
      path: '/applications',
      name: 'applications',
      // Lazy Loading: Der Code dieser Ansicht wird erst geladen, wenn man sie öffnet
      component: () => import('@/views/ApplicationsView.vue'),
      meta: { title: 'Bewerbungen' },
    },
    {
      path: '/applications/new',
      name: 'application-create',
      component: () => import('@/views/ApplicationCreateView.vue'),
      meta: { title: 'Bewerbung anlegen' },
    },
    {
      // :id(\\d+) = nur Zahlen; /applications/abc landet bei "nicht gefunden"
      path: '/applications/:id(\\d+)',
      name: 'application-detail',
      component: () => import('@/views/ApplicationDetailView.vue'),
      // Die id kommt als Prop in die Komponente, als Zahl statt als Text
      props: (route) => ({ id: Number(route.params.id) }),
      meta: { title: 'Bewerbung bearbeiten' },
    },
    {
      path: '/:pathMatch(.*)*',
      name: 'not-found',
      component: () => import('@/views/NotFoundView.vue'),
      meta: { title: 'Nicht gefunden' },
    },
  ],
})

// Titel im Browser-Tab je Seite
router.afterEach((to) => {
  document.title = to.meta.title ? `${to.meta.title} – Stellenlotse` : 'Stellenlotse'
})

export default router
