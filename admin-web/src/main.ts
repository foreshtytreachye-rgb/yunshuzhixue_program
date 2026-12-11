import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import {
  ArrowDown,
  ArrowLeft,
  ArrowRight,
  ArrowUp,
  Check,
  CircleCheck,
  CircleClose,
  Close,
  Delete,
  Download,
  Edit,
  House,
  Key,
  Lock,
  Management,
  Plus,
  QuestionFilled,
  RefreshLeft,
  RefreshRight,
  Right,
  Search,
  SwitchButton,
  Upload,
  UploadFilled,
  User,
  VideoPlay,
  View
} from '@element-plus/icons-vue'
import App from './App.vue'
import router from './router'
import { permission } from './directives/permission'
import './styles/index.css'

const icons = {
  ArrowDown, ArrowLeft, ArrowRight, ArrowUp, Check, CircleCheck, CircleClose, Close, Delete, Download, Edit,
  House, Key, Lock, Management, Plus, QuestionFilled, RefreshLeft, RefreshRight,
  Right, Search, SwitchButton, Upload, UploadFilled, User, VideoPlay, View
}

const app = createApp(App)

Object.entries(icons).forEach(([name, component]) => {
  app.component(name, component)
})

app.use(createPinia())
app.use(router)
app.use(ElementPlus)
app.directive('permission', permission)
app.mount('#app')
