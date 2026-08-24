import {createRouter, createWebHistory} from "vue-router"
import Login from '../views/Login.vue'
import Home from '../views/Home.vue'
import PatientList from '../views/PatientList.vue'
import Admission from "../views/Admission.vue";
import Dossier from '../views/Dossier.vue'
import Prescription from '../views/Prescription.vue'
import Drug from '../views/Drug.vue'
import Stock from '../views/Stock.vue'
import Pay from '../views/Pay.vue'
import Dispense from '../views/Dispense.vue'

const routes = [
    {path: '/login', component: Login},
    {path: '/home', component: Home},
    {path: '/patients', component: PatientList},
    {path: '/admission', component: Admission},
    {path: '/dossier', component: Dossier},
    {path: '/prescription', component: Prescription},
    {path: '/drug', component: Drug},
    {path: '/stock', component: Stock},
    {path: '/pay', component: Pay},
    {path: '/dispense', component: Dispense},
    {path: '/', redirect: '/login'}
]
const router = createRouter({
    history: createWebHistory(),
    routes
})

export default router
