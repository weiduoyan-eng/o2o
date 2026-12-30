<script setup>
import Storefront from "./Storefront.vue"
import { ref } from 'vue'
import { wxLogin, refreshToken, getUserProfile, bindReferral, generatePoster, reverseGeo, routeWarehouse, nearbyWarehouses, getMockToken, getFences, createFence, updateFence, deleteFence, getBanners, getProducts, getProductDetail, getProductStock, topupSuggest, submitGreetingCard, precheckOrder, createOrder, getOrders, getOrderDetail, payOrder, cancelOrder, refundOrder, confirmReceipt, getOrderStatusLog, getCallbackSign, sendPaymentCallback, getRefundCallbackSign, sendRefundCallback, createDelivery, getDeliveryTrack, addDeliveryTip, escalateDelivery, getDeliveryCallbackSign, sendDeliveryCallback, getSettlementLedger, getSettlementSummary, getSettlementStatements, exportStatements, getExportTask, downloadExportTask, executeProfitShare, rollbackProfitShare, getProfitShareCallbackSign, sendProfitShareCallback, getProfitShareCallbackState, getAdminWarehouses, createAdminWarehouse, auditAdminWarehouse, updateAdminWarehouseStatus, getAdminProducts, createAdminProduct, updateAdminProduct, getAdminOrders, interveneAdminOrder, getAdminDashboardOverview, getAdminFulfillmentReport, getAdminAuditLogs, createVoiceCall, getVoiceCall, createNotification } from './api/auth'

const code = ref('wx-code-demo-001')
const referrerId = ref(new URLSearchParams(window.location.search).get('referrerId') || 'MKT-0088')
const loading = ref(false)
const result = ref(null)
const error = ref('')
const raw = ref('')
const copied = ref(false)
const refreshTokenInput = ref('')
const refreshing = ref(false)
const refreshResult = ref(null)
const refreshError = ref('')
const refreshRaw = ref('')
const profile = ref(null)
const profileError = ref('')
const profileRaw = ref('')
const loadingProfile = ref(false)
const bindReferrerId = ref('WH-003')
const bindSource = ref('SOLAR_CODE')
const binding = ref(false)
const bindResult = ref(null)
const bindError = ref('')
const bindRaw = ref('')
const posterScene = ref('HOME')
const posterProductId = ref('')
const generatingPoster = ref(false)
const posterResult = ref(null)
const posterError = ref('')
const posterRaw = ref('')
const geoLng = ref('113.95')
const geoLat = ref('22.54')
const geoLoading = ref(false)
const geoResult = ref(null)
const geoError = ref('')
const geoRaw = ref('')
const routeSkuIds = ref('SKU-1001-01')
const routeLoading = ref(false)
const routeResult = ref(null)
const routeError = ref('')
const routeRaw = ref('')
const nearbyRadius = ref('3000')
const nearbyLoading = ref(false)
const nearbyResult = ref(null)
const nearbyError = ref('')
const nearbyRaw = ref('')
const adminToken = ref('')
const adminRole = ref('')
const adminLoading = ref(false)
const adminError = ref('')
const fenceWarehouseId = ref('')
const fenceDistrict = ref('')
const fencePage = ref(1)
const fencePageSize = ref(20)
const fenceLoading = ref(false)
const fenceResult = ref(null)
const fenceError = ref('')
const fenceRaw = ref('')
const fenceForm = ref({
  id: '',
  warehouseId: '1001',
  district: '南山区',
  polygon: '[[113.90,22.56],[113.98,22.56],[113.98,22.50],[113.90,22.50]]',
  enabled: true,
  version: ''
})
const fenceWriteLoading = ref('')
const fenceWriteError = ref('')
const fenceWriteRaw = ref('')
const bannerPosition = ref('HOME_TOP')
const bannerLoading = ref(false)
const bannerResult = ref(null)
const bannerError = ref('')
const bannerRaw = ref('')
const productFilters = ref({
  keyword: '',
  categoryId: '',
  warehouseId: '',
  minPrice: '',
  maxPrice: '',
  page: 1,
  pageSize: 20
})
const productLoading = ref(false)
const productResult = ref(null)
const productError = ref('')
const productRaw = ref('')
const detailId = ref('SPU-1001')
const detailLoading = ref(false)
const detailResult = ref(null)
const detailError = ref('')
const detailRaw = ref('')
const stockId = ref('SPU-1001')
const stockWarehouseId = ref('1001')
const stockLoading = ref(false)
const stockResult = ref(null)
const stockError = ref('')
const stockRaw = ref('')
const topupItems = ref('[{"skuId":"SKU-1003-01","qty":1}]')
const topupWarehouseId = ref('1001')
const topupLoading = ref(false)
const topupResult = ref(null)
const topupError = ref('')
const topupRaw = ref('')
const TOPUP_SCENARIOS = {
  gap: '[{"skuId":"SKU-1003-01","qty":1}]',
  full: '[{"skuId":"SKU-1001-01","qty":1}]',
  empty: '[]'
}
const cardContent = ref('生日快乐，万事顺意')
const cardKey = ref('gc-web-demo-001')
const cardLoading = ref(false)
const cardResult = ref(null)
const cardError = ref('')
const cardRaw = ref('')

function newCardKey() {
  cardKey.value = 'gc-web-' + Date.now() + '-' + Math.floor(Math.random() * 1000)
}
const precheckItems = ref('[{"skuId":"SKU-1001-01","qty":1}]')
const precheckLng = ref('113.95')
const precheckLat = ref('22.535')
const precheckLoading = ref(false)
const precheckResult = ref(null)
const precheckError = ref('')
const precheckRaw = ref('')
const PRECHECK_SCENARIOS = {
  full: '[{"skuId":"SKU-1001-01","qty":1}]',
  partial: '[{"skuId":"SKU-1003-01","qty":1}]',
  insufficient: '[{"skuId":"SKU-1004-01","qty":20}]',
  badQty: '[{"skuId":"SKU-1001-01","qty":0}]'
}
const orderItems = ref('[{"skuId":"SKU-1001-01","qty":1}]')
const orderWarehouseId = ref('1001')
const orderReceiver = ref('张先生')
const orderPhone = ref('138****8888')
const orderDetail = ref('深圳市南山区科技园南区 A1 栋 1001')
const orderGreetingCard = ref('生日快乐')
const orderKey = ref('ord-web-demo-001')
const orderLoading = ref(false)
const orderResult = ref(null)
const orderError = ref('')
const orderRaw = ref('')
const orderListStatus = ref('')
const orderListPage = ref('1')
const orderListPageSize = ref('20')
const orderListLoading = ref(false)
const orderListError = ref('')
const orderListData = ref(null)
const orderListRaw = ref('')
const orderDetailNo = ref('')
const orderDetailLoading = ref(false)
const orderDetailError = ref('')
const orderDetailData = ref(null)
const orderDetailRaw = ref('')
const payOrderNo = ref('')
const payChannel = ref('WECHAT_PAY')
const payLoading = ref(false)
const payError = ref('')
const payResult = ref(null)
const payRaw = ref('')
const cancelOrderNo = ref('')
const cancelReason = ref('')
const cancelLoading = ref(false)
const cancelError = ref('')
const cancelResult = ref(null)
const cancelRaw = ref('')
const refundOrderNo = ref('')
const refundReason = ref('')
const refundAmount = ref('')
const refundEvidence = ref('')
const refundKey = ref('')
const refundLoading = ref(false)
const refundError = ref('')
const refundResult = ref(null)
const refundRaw = ref('')
const receiptOrderNo = ref('')
const receiptRole = ref('CONSUMER')
const receiptLoading = ref(false)
const receiptError = ref('')
const receiptResult = ref(null)
const receiptRaw = ref('')
const statusLogOrderNo = ref('')
const statusLogTokenRole = ref('HQ')
const statusLogLoading = ref(false)
const statusLogError = ref('')
const statusLogResult = ref(null)
const statusLogRaw = ref('')
const callbackPayNo = ref('')
const callbackOrderNo = ref('')
const callbackAmount = ref('29.90')
const callbackResult = ref('SUCCESS')
const callbackScenario = ref('VALID')
const callbackLoading = ref(false)
const callbackError = ref('')
const callbackDone = ref('')
const callbackRaw = ref('')
const refundCallbackNo = ref('')
const refundCallbackOrderNo = ref('')
const refundCallbackAmount = ref('29.90')
const refundCallbackResult = ref('SUCCESS')
const refundCallbackSign = ref('')
const refundCallbackTs = ref('')
const refundCallbackScenario = ref('VALID')
const refundCallbackLoading = ref(false)
const refundCallbackError = ref('')
const refundCallbackDone = ref('')
const refundCallbackRaw = ref('')
const deliveryOrderNo = ref('O202612220000902')
const deliveryPickupJson = ref('{"receiver":"仓库管理员","phone":"138****0001","detail":"深圳市南山区科技园南区 A1","lng":113.95,"lat":22.54}')
const deliveryDropJson = ref('{"receiver":"张先生","phone":"138****8888","detail":"深圳市南山区科技园南区 A1 栋 1001","lng":113.964,"lat":22.532}')
const deliveryProvider = ref('')
const deliveryFailProvider = ref('')
const deliveryRole = ref('HQ')
const deliveryLoading = ref(false)
const deliveryError = ref('')
const deliveryResult = ref(null)
const deliveryRaw = ref('')
const trackDeliveryNo = ref('D202612220000904')
const trackRole = ref('CONSUMER')
const trackLoading = ref(false)
const trackError = ref('')
const trackResult = ref(null)
const trackRaw = ref('')
const tipDeliveryNo = ref('D202612220000902')
const tipAmount = ref('2.00')
const tipRole = ref('HQ')
const tipKey = ref('')
const tipLoading = ref(false)
const tipError = ref('')
const tipDone = ref('')
const tipRaw = ref('')
const escDeliveryNo = ref('D202612220000902')
const escAction = ref('VOICE_CALL')
const escReason = ref('WAREHOUSE_TIMEOUT')
const escRole = ref('HQ')
const escKey = ref('')
const escFailProvider = ref('')
const escLoading = ref(false)
const escError = ref('')
const escDone = ref('')
const escRaw = ref('')
const dcDeliveryNo = ref('D202612220000902')
const dcStatus = ref('ACCEPTED')
const dcOccurredAt = ref('')
const dcLng = ref('113.950')
const dcLat = ref('22.540')
const dcLoading = ref(false)
const dcError = ref('')
const dcDone = ref('')
const dcRaw = ref('')
const slRole = ref('HQ')
const slPartyType = ref('')
const slPartyId = ref('')
const slPeriodStart = ref('')
const slPeriodEnd = ref('')
const slPage = ref('1')
const slPageSize = ref('20')
const slLoading = ref(false)
const slError = ref('')
const slDone = ref('')
const slRaw = ref('')
const ssRole = ref('HQ')
const ssPeriod = ref('')
const ssPartyType = ref('')
const ssPartyId = ref('')
const ssStatus = ref('')
const ssLoading = ref(false)
const ssError = ref('')
const ssDone = ref('')
const ssRaw = ref('')
const stRole = ref('HQ')
const stPeriod = ref('')
const stPartyId = ref('')
const stPage = ref('1')
const stPageSize = ref('20')
const stLoading = ref(false)
const stError = ref('')
const stDone = ref('')
const stRaw = ref('')
const exRole = ref('HQ')
const exPeriod = ref('2026-12')
const exPartyId = ref('')
const exFormat = ref('CSV')
const exKey = ref('')
const exTaskId = ref('')
const exTaskDetail = ref(null)
const exLoading = ref(false)
const exDownloading = ref(false)
const exError = ref('')
const exDone = ref('')
const exRaw = ref('')
const psRole = ref('HQ')
const psOrderNo = ref('O202612220000904')
const psRefundNo = ref('R202612220000905')
const psKey = ref('')
const psSkipDelay = ref(true)
const psFailProvider = ref('')
const psLoading = ref(false)
const psError = ref('')
const psDone = ref('')
const psRaw = ref('')
const pscbShareNo = ref('')
const pscbOrderNo = ref('')
const pscbResult = ref('SUCCESS')
const pscbReceivers = ref('')
const pscbLoading = ref(false)
const pscbError = ref('')
const pscbDone = ref('')
const pscbRaw = ref('')
const pscbState = ref(null)
const awRole = ref('HQ')
const awStatus = ref('')
const awDistrict = ref('')
const awPage = ref(1)
const awPageSize = ref(20)
const awLoading = ref(false)
const awError = ref('')
const awResult = ref(null)
const awRaw = ref('')
const awCreateName = ref('')
const awCreateOwner = ref('W-009')
const awCreateLng = ref('113.9800000')
const awCreateLat = ref('22.5600000')
const awCreateHours = ref('09:00-22:00')
const awCreateRadius = ref(3000)
const awCreatePhone = ref('138****0009')
const awCreateAddress = ref('深圳市南山区高新南一道 D9')
const awCreateKey = ref('')
const awCreateLoading = ref(false)
const awCreateError = ref('')
const awCreateDone = ref('')
const awCreateRaw = ref('')
const awAuditId = ref('1004')
const awAuditResult = ref('PASS')
const awAuditRemark = ref('资质齐全，同意入驻')
const awAuditLoading = ref(false)
const awAuditError = ref('')
const awAuditDone = ref('')
const awAuditRaw = ref('')
const awStatusId = ref('1004')
const awStatusValue = ref('ONLINE')
const awStatusRole = ref('HQ')
const awStatusUserId = ref('W-001')
const awStatusLoading = ref(false)
const awStatusError = ref('')
const awStatusDone = ref('')
const awStatusRaw = ref('')
const apRole = ref('HQ')
const apSpuId = ref('')
const apShelfCode = ref('')
const apStatus = ref('')
const apPage = ref(1)
const apPageSize = ref(20)
const apLoading = ref(false)
const apError = ref('')
const apResult = ref(null)
const apRaw = ref('')
const apcRole = ref('HQ')
const apcTitle = ref('')
const apcPrice = ref('')
const apcShelfCode = ref('')
const apcImages = ref('')
const apcSubtitle = ref('')
const apcOriginalPrice = ref('')
const apcCategoryId = ref('')
const apcSupportCard = ref(false)
const apcBundleItems = ref('')
const apcIdempotencyKey = ref('')
const apcLoading = ref(false)
const apcError = ref('')
const apcDone = ref('')
const apcRaw = ref('')
const apuRole = ref('HQ')
const apuId = ref('3001')
const apuTitle = ref('')
const apuPrice = ref('')
const apuShelfCode = ref('')
const apuImages = ref('')
const apuStatus = ref('')
const apuBundleItems = ref('')
const apuSupportCard = ref('')
const apuLoading = ref(false)
const apuError = ref('')
const apuDone = ref('')
const apuRaw = ref('')
const aoRole = ref('HQ')
const aoStatus = ref('')
const aoWarehouseId = ref('')
const aoStartTime = ref('')
const aoEndTime = ref('')
const aoExceptionOnly = ref(false)
const aoPage = ref(1)
const aoPageSize = ref(20)
const aoLoading = ref(false)
const aoError = ref('')
const aoResult = ref(null)
const aoRaw = ref('')
const aiRole = ref('HQ')
const aiOrderNo = ref('O202612220000904')
const aiAction = ref('RESCHEDULE')
const aiReason = ref('')
const aiKey = ref('')
const aiLoading = ref(false)
const aiError = ref('')
const aiDone = ref('')
const aiRaw = ref('')
const adRole = ref('HQ')
const adDays = ref(7)
const adLoading = ref(false)
const adError = ref('')
const adResult = ref(null)
const adRaw = ref('')
const frRole = ref('HQ')
const frLoading = ref(false)
const frError = ref('')
const frDone = ref('')
const frResult = ref(null)
const frRaw = ref('')
const alRole = ref('HQ')
const alPage = ref(1)
const alPageSize = ref(20)
const alOrderNo = ref('')
const alLoading = ref(false)
const alError = ref('')
const alDone = ref('')
const alResult = ref(null)
const alRaw = ref('')
const vcRole = ref('HQ')
const vcPhone = ref('13800000001')
const vcWarehouseId = ref('1001')
const vcOrderNo = ref('O202612220000901')
const vcTemplate = ref('WAREHOUSE_ACCEPT_TIMEOUT')
const vcLoading = ref(false)
const vcError = ref('')
const vcDone = ref('')
const vcResult = ref(null)
const vcRaw = ref('')
const vcdId = ref('')
const vcdRole = ref('HQ')
const vcdLoading = ref(false)
const vcdDone = ref('')
const vcdError = ref('')
const vcdResult = ref(null)
const vcdRaw = ref('')
const ntRole = ref('HQ')
const ntUserId = ref('U202612220001')
const ntTemplate = ref('ORDER_DELIVERING')
const ntChannel = ref('IN_APP')
const ntParams = ref('{"orderNo":"O202612220000904"}')
const ntLoading = ref(false)
const ntDone = ref('')
const ntError = ref('')
const ntResult = ref(null)
const ntRaw = ref('')
const ORDER_SCENARIOS = {
  full: '[{"skuId":"SKU-1001-01","qty":1}]',
  partial: '[{"skuId":"SKU-1003-01","qty":1}]',
  insufficient: '[{"skuId":"SKU-1006-01","qty":99}]',
  badQty: '[{"skuId":"SKU-1001-01","qty":0}]'
}
function newOrderKey() {
  orderKey.value = 'ord-web-' + Date.now() + '-' + Math.floor(Math.random() * 1000)
}

async function loadProfile(token) {
  loadingProfile.value = true
  profileError.value = ''
  profile.value = null
  profileRaw.value = ''
  try {
    const { data } = await getUserProfile(token || result.value.token)
    profileRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      profile.value = data.data
    } else {
      profileError.value = `${data.code} · ${data.message}`
    }
  } catch (e) {
    const body = e.response?.data
    profileError.value = body ? `${body.code} · ${body.message}` : e.message
    profileRaw.value = JSON.stringify(body || { error: e.message }, null, 2)
  } finally {
    loadingProfile.value = false
  }
}

async function handleBind() {
  if (!result.value?.token) return
  binding.value = true
  bindError.value = ''
  bindResult.value = null
  bindRaw.value = ''
  try {
    const { data } = await bindReferral(result.value.token, {
      referrerId: bindReferrerId.value,
      source: bindSource.value
    })
    bindRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      bindResult.value = data.data
      loadProfile(result.value.token)
    } else {
      bindError.value = `${data.code} · ${data.message}`
    }
  } catch (e) {
    const body = e.response?.data
    bindError.value = body ? `${body.code} · ${body.message}` : e.message
    bindRaw.value = JSON.stringify(body || { error: e.message }, null, 2)
  } finally {
    binding.value = false
  }
}

async function handleGeneratePoster() {
  if (!result.value?.token) return
  generatingPoster.value = true
  posterError.value = ''
  posterResult.value = null
  posterRaw.value = ''
  try {
    const { data } = await generatePoster(result.value.token, {
      scene: posterScene.value,
      ...(posterProductId.value.trim() ? { productId: posterProductId.value.trim() } : {})
    })
    posterRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      posterResult.value = data.data
    } else {
      posterError.value = `${data.code} · ${data.message}`
    }
  } catch (e) {
    const body = e.response?.data
    posterError.value = body ? `${body.code} · ${body.message}` : e.message
    posterRaw.value = JSON.stringify(body || { error: e.message }, null, 2)
  } finally {
    generatingPoster.value = false
  }
}

function pickPoint(lng, lat) {
  geoLng.value = String(lng)
  geoLat.value = String(lat)
}

async function handleReverseGeo() {
  if (!result.value?.token) return
  geoLoading.value = true
  geoError.value = ''
  geoResult.value = null
  geoRaw.value = ''
  try {
    const { data } = await reverseGeo(result.value.token, geoLng.value, geoLat.value)
    geoRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      geoResult.value = data.data
    } else {
      geoError.value = `${data.code} · ${data.message}`
    }
  } catch (e) {
    const body = e.response?.data
    geoError.value = body ? `${body.code} · ${body.message}` : e.message
    geoRaw.value = JSON.stringify(body || { error: e.message }, null, 2)
  } finally {
    geoLoading.value = false
  }
}

function pickRouteScene(lng, lat, skus) {
  geoLng.value = String(lng)
  geoLat.value = String(lat)
  routeSkuIds.value = skus
}

function pickNearbyScene(lng, lat, radius) {
  geoLng.value = String(lng)
  geoLat.value = String(lat)
  nearbyRadius.value = radius
}

async function handleRoute() {
  if (!result.value?.token) return
  routeLoading.value = true
  routeError.value = ''
  routeResult.value = null
  routeRaw.value = ''
  try {
    const { data } = await routeWarehouse(result.value.token, {
      lng: geoLng.value,
      lat: geoLat.value,
      skuIds: routeSkuIds.value
    })
    routeRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      routeResult.value = data.data
    } else {
      routeError.value = `${data.code} · ${data.message}`
    }
  } catch (e) {
    const body = e.response?.data
    routeError.value = body ? `${body.code} · ${body.message}` : e.message
    routeRaw.value = JSON.stringify(body || { error: e.message }, null, 2)
  } finally {
    routeLoading.value = false
  }
}

async function handleNearby() {
  if (!result.value?.token) return
  nearbyLoading.value = true
  nearbyError.value = ''
  nearbyResult.value = null
  nearbyRaw.value = ''
  try {
    const { data } = await nearbyWarehouses(result.value.token, {
      lng: geoLng.value,
      lat: geoLat.value,
      radius: nearbyRadius.value
    })
    nearbyRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      nearbyResult.value = data.data
    } else {
      nearbyError.value = `${data.code} · ${data.message}`
    }
  } catch (e) {
    const body = e.response?.data
    nearbyError.value = body ? `${body.code} · ${body.message}` : e.message
    nearbyRaw.value = JSON.stringify(body || { error: e.message }, null, 2)
  } finally {
    nearbyLoading.value = false
  }
}

async function handleMockToken(role) {
  adminLoading.value = true
  adminError.value = ''
  fenceError.value = ''
  try {
    const { data } = await getMockToken(role)
    adminToken.value = data.data.token
    adminRole.value = data.data.role
  } catch (e) {
    const body = e.response?.data
    adminError.value = body ? `${body.code} · ${body.message}` : e.message
  } finally {
    adminLoading.value = false
  }
}

async function handleFences() {
  fenceLoading.value = true
  fenceError.value = ''
  fenceResult.value = null
  fenceRaw.value = ''
  try {
    const { data } = await getFences(adminToken.value || result.value?.token, {
      warehouseId: fenceWarehouseId.value,
      district: fenceDistrict.value,
      page: fencePage.value,
      pageSize: fencePageSize.value
    })
    fenceRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      fenceResult.value = data.data
    } else {
      fenceError.value = `${data.code} · ${data.message}`
    }
  } catch (e) {
    const body = e.response?.data
    fenceError.value = body ? `${body.code} · ${body.message}` : e.message
    fenceRaw.value = JSON.stringify(body || { error: e.message }, null, 2)
  } finally {
    fenceLoading.value = false
  }
}

function fillFenceForm(f) {
  fenceForm.value = {
    id: f.id,
    warehouseId: f.warehouseId,
    district: f.district,
    polygon: JSON.stringify(f.polygon),
    enabled: f.enabled,
    version: String(f.version)
  }
  fenceWriteError.value = ''
}

async function handleFenceWrite(action) {
  const token = adminToken.value || result.value?.token
  if (action === 'DELETE' && !fenceForm.value.id) {
    fenceWriteError.value = '请先填写要操作的围栏 id'
    return
  }
  fenceWriteLoading.value = action
  fenceWriteError.value = ''
  fenceWriteRaw.value = ''
  try {
    let body
    if (action === 'POST' || action === 'PUT') {
      let polygon
      try {
        polygon = JSON.parse(fenceForm.value.polygon)
      } catch {
        fenceWriteError.value = 'polygon 不是合法 JSON 数组'
        return
      }
      body = {
        warehouseId: fenceForm.value.warehouseId,
        district: fenceForm.value.district,
        polygon,
        enabled: fenceForm.value.enabled
      }
      if (action === 'PUT' && fenceForm.value.version !== '') {
        body.version = Number(fenceForm.value.version)
      }
    }
    const { data } = action === 'POST'
      ? await createFence(token, body)
      : action === 'PUT'
        ? await updateFence(token, fenceForm.value.id, body)
        : await deleteFence(token, fenceForm.value.id)
    fenceWriteRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      if (action === 'POST' && data.data?.id) fenceForm.value.id = data.data.id
      if (action === 'PUT' && data.data?.version) fenceForm.value.version = String(data.data.version)
      if (action === 'DELETE') fenceForm.value.id = ''
      await handleFences()
    } else {
      fenceWriteError.value = `${data.code} · ${data.message}`
    }
  } catch (e) {
    const resp = e.response?.data
    fenceWriteError.value = resp ? `${resp.code} · ${resp.message}` : e.message
    fenceWriteRaw.value = JSON.stringify(resp || { error: e.message }, null, 2)
  } finally {
    fenceWriteLoading.value = ''
  }
}

async function handleBanners(position = bannerPosition.value) {
  bannerPosition.value = position
  bannerLoading.value = true
  bannerError.value = ''
  bannerResult.value = null
  bannerRaw.value = ''
  try {
    const { data } = await getBanners(position)
    bannerRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      bannerResult.value = data.data
    } else {
      bannerError.value = `${data.code} · ${data.message}`
    }
  } catch (e) {
    const body = e.response?.data
    bannerError.value = body ? `${body.code} · ${body.message}` : e.message
    bannerRaw.value = JSON.stringify(body || { error: e.message }, null, 2)
  } finally {
    bannerLoading.value = false
  }
}

async function handleProducts(overrides = null) {
  if (overrides) {
    productFilters.value = { ...productFilters.value, ...overrides }
  }
  const params = {}
  for (const [k, v] of Object.entries(productFilters.value)) {
    if (v !== '' && v !== null && v !== undefined) params[k] = v
  }
  productLoading.value = true
  productError.value = ''
  productResult.value = null
  productRaw.value = ''
  try {
    const { data } = await getProducts(params)
    productRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      productResult.value = data.data
    } else {
      productError.value = `${data.code} · ${data.message}`
    }
  } catch (e) {
    const body = e.response?.data
    productError.value = body ? `${body.code} · ${body.message}` : e.message
    productRaw.value = JSON.stringify(body || { error: e.message }, null, 2)
  } finally {
    productLoading.value = false
  }
}

async function handleProductDetail(id = detailId.value) {
  detailId.value = id
  detailLoading.value = true
  detailError.value = ''
  detailResult.value = null
  detailRaw.value = ''
  try {
    const { data } = await getProductDetail(id)
    detailRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      detailResult.value = data.data
    } else {
      detailError.value = `${data.code} · ${data.message}`
    }
  } catch (e) {
    const body = e.response?.data
    detailError.value = body ? `${body.code} · ${body.message}` : e.message
    detailRaw.value = JSON.stringify(body || { error: e.message }, null, 2)
  } finally {
    detailLoading.value = false
  }
}

async function handleProductStock(id = stockId.value, warehouseId = stockWarehouseId.value) {
  stockId.value = id
  stockWarehouseId.value = warehouseId
  stockLoading.value = true
  stockError.value = ''
  stockResult.value = null
  stockRaw.value = ''
  try {
    const { data } = await getProductStock(result.value?.token, id, warehouseId)
    stockRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      stockResult.value = data.data
    } else {
      stockError.value = `${data.code} · ${data.message}`
    }
  } catch (e) {
    const body = e.response?.data
    stockError.value = body ? `${body.code} · ${body.message}` : e.message
    stockRaw.value = JSON.stringify(body || { error: e.message }, null, 2)
  } finally {
    stockLoading.value = false
  }
}

async function handleTopupSuggest(itemsJson = topupItems.value, warehouseId = topupWarehouseId.value) {
  topupItems.value = itemsJson
  topupWarehouseId.value = warehouseId
  let items
  try {
    items = JSON.parse(itemsJson)
  } catch {
    topupError.value = 'items 不是合法 JSON 数组'
    return
  }
  topupLoading.value = true
  topupError.value = ''
  topupResult.value = null
  topupRaw.value = ''
  try {
    const { data } = await topupSuggest(result.value?.token, { items, warehouseId })
    topupRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      topupResult.value = data.data
    } else {
      topupError.value = `${data.code} · ${data.message}`
    }
  } catch (e) {
    const body = e.response?.data
    topupError.value = body ? `${body.code} · ${body.message}` : e.message
    topupRaw.value = JSON.stringify(body || { error: e.message }, null, 2)
  } finally {
    topupLoading.value = false
  }
}

async function handleGreetingCard(content = cardContent.value, key = cardKey.value) {
  cardContent.value = content
  cardKey.value = key
  cardLoading.value = true
  cardError.value = ''
  cardResult.value = null
  cardRaw.value = ''
  try {
    const { data } = await submitGreetingCard(result.value?.token, { content }, key)
    cardRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      cardResult.value = data.data
    } else {
      cardError.value = `${data.code} · ${data.message}`
    }
  } catch (e) {
    const body = e.response?.data
    cardError.value = body ? `${body.code} · ${body.message}` : e.message
    cardRaw.value = JSON.stringify(body || { error: e.message }, null, 2)
  } finally {
    cardLoading.value = false
  }
}

async function handlePrecheck(itemsJson = precheckItems.value, lng = precheckLng.value, lat = precheckLat.value) {
  precheckItems.value = itemsJson
  precheckLng.value = String(lng)
  precheckLat.value = String(lat)
  let items
  try {
    items = JSON.parse(itemsJson)
  } catch {
    precheckError.value = 'items 不是合法 JSON 数组'
    return
  }
  precheckLoading.value = true
  precheckError.value = ''
  precheckResult.value = null
  precheckRaw.value = ''
  try {
    const { data } = await precheckOrder(result.value?.token, {
      items, lng: Number(lng), lat: Number(lat)
    })
    precheckRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      precheckResult.value = data.data
    } else {
      precheckError.value = `${data.code} · ${data.message}`
    }
  } catch (e) {
    const body = e.response?.data
    precheckError.value = body ? `${body.code} · ${body.message}` : e.message
    precheckRaw.value = JSON.stringify(body || { error: e.message }, null, 2)
  } finally {
    precheckLoading.value = false
  }
}

async function handleCreateOrder(itemsJson = orderItems.value, key = orderKey.value,
                                  warehouseId = orderWarehouseId.value) {
  orderItems.value = itemsJson
  orderKey.value = key
  orderWarehouseId.value = String(warehouseId)
  let items
  try {
    items = JSON.parse(itemsJson)
  } catch {
    orderError.value = 'items 不是合法 JSON 数组'
    return
  }
  orderLoading.value = true
  orderError.value = ''
  orderResult.value = null
  orderRaw.value = ''
  try {
    const { data } = await createOrder(result.value?.token, {
      items,
      warehouseId: String(warehouseId),
      address: {
        receiver: orderReceiver.value,
        phone: orderPhone.value,
        detail: orderDetail.value,
        location: { lng: Number(precheckLng.value), lat: Number(precheckLat.value) }
      },
      greetingCard: orderGreetingCard.value || undefined
    }, key)
    orderRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      orderResult.value = data.data
    } else {
      orderError.value = `${data.code} · ${data.message}`
    }
  } catch (e) {
    const body = e.response?.data
    orderError.value = body ? `${body.code} · ${body.message}` : e.message
    orderRaw.value = JSON.stringify(body || { error: e.message }, null, 2)
    if (body?.code === 40903 && body.data) {
      orderResult.value = body.data
    }
  } finally {
    orderLoading.value = false
  }
}

async function handleOrderList(status = orderListStatus.value,
                                page = orderListPage.value, pageSize = orderListPageSize.value) {
  orderListStatus.value = status
  orderListPage.value = String(page)
  orderListPageSize.value = String(pageSize)
  orderListLoading.value = true
  orderListError.value = ''
  orderListData.value = null
  orderListRaw.value = ''
  try {
    const params = { page: Number(page), pageSize: Number(pageSize) }
    if (status) params.status = status
    const { data } = await getOrders(result.value?.token, params)
    orderListRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      orderListData.value = data.data
    } else {
      orderListError.value = `${data.code} · ${data.message}`
    }
  } catch (e) {
    const body = e.response?.data
    orderListError.value = body ? `${body.code} · ${body.message}` : e.message
    orderListRaw.value = JSON.stringify(body || { error: e.message }, null, 2)
  } finally {
    orderListLoading.value = false
  }
}

async function handleOrderDetail(orderNo = orderDetailNo.value) {
  orderDetailNo.value = orderNo || ''
  if (!orderDetailNo.value.trim()) {
    orderDetailError.value = '请输入订单号'
    return
  }
  orderDetailLoading.value = true
  orderDetailError.value = ''
  orderDetailData.value = null
  orderDetailRaw.value = ''
  try {
    const { data } = await getOrderDetail(result.value?.token, orderDetailNo.value.trim())
    orderDetailRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      orderDetailData.value = data.data
    } else {
      orderDetailError.value = `${data.code} · ${data.message}`
    }
  } catch (e) {
    const body = e.response?.data
    orderDetailError.value = body ? `${body.code} · ${body.message}` : e.message
    orderDetailRaw.value = JSON.stringify(body || { error: e.message }, null, 2)
  } finally {
    orderDetailLoading.value = false
  }
}

async function handlePayOrder(orderNo = payOrderNo.value) {
  payOrderNo.value = orderNo || ''
  if (!payOrderNo.value.trim()) {
    payError.value = '请输入订单号'
    return
  }
  payLoading.value = true
  payError.value = ''
  payResult.value = null
  payRaw.value = ''
  try {
    const { data } = await payOrder(result.value?.token, payOrderNo.value.trim(), payChannel.value)
    payRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      payResult.value = data.data
    } else {
      payError.value = `${data.code} · ${data.message}`
    }
  } catch (e) {
    const body = e.response?.data
    payError.value = body ? `${body.code} · ${body.message}` : e.message
    payRaw.value = JSON.stringify(body || { error: e.message }, null, 2)
  } finally {
    payLoading.value = false
  }
}

async function handleCancelOrder(orderNo = cancelOrderNo.value) {
  cancelOrderNo.value = orderNo || ''
  if (!cancelOrderNo.value.trim()) {
    cancelError.value = '请输入订单号'
    return
  }
  cancelLoading.value = true
  cancelError.value = ''
  cancelResult.value = null
  cancelRaw.value = ''
  try {
    const { data } = await cancelOrder(result.value?.token, cancelOrderNo.value.trim(), cancelReason.value)
    cancelRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      cancelResult.value = data.data
    } else {
      cancelError.value = `${data.code} · ${data.message}`
    }
  } catch (e) {
    const body = e.response?.data
    cancelError.value = body ? `${body.code} · ${body.message}` : e.message
    cancelRaw.value = JSON.stringify(body || { error: e.message }, null, 2)
  } finally {
    cancelLoading.value = false
  }
}

async function handleRefundOrder(orderNo = refundOrderNo.value,
                                  reason = refundReason.value,
                                  amount = refundAmount.value,
                                  evidence = refundEvidence.value,
                                  key = refundKey.value) {
  refundOrderNo.value = orderNo || ''
  refundReason.value = reason || ''
  refundAmount.value = amount || ''
  refundEvidence.value = evidence || ''
  refundKey.value = key || ''
  if (!refundOrderNo.value.trim()) {
    refundError.value = '请输入订单号'
    return
  }
  const body = { reason: refundReason.value.trim() }
  if (refundAmount.value.trim()) body.amount = refundAmount.value.trim()
  if (refundEvidence.value.trim()) {
    body.evidence = refundEvidence.value.split(',').map(s => s.trim()).filter(Boolean)
  }
  refundLoading.value = true
  refundError.value = ''
  refundResult.value = null
  refundRaw.value = ''
  try {
    const { data } = await refundOrder(result.value?.token, refundOrderNo.value.trim(), body,
      refundKey.value.trim() || undefined)
    refundRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      refundResult.value = data.data
    } else {
      refundError.value = `${data.code} · ${data.message}`
    }
  } catch (e) {
    const bodyErr = e.response?.data
    refundError.value = bodyErr ? `${bodyErr.code} · ${bodyErr.message}` : e.message
    refundRaw.value = JSON.stringify(bodyErr || { error: e.message }, null, 2)
  } finally {
    refundLoading.value = false
  }
}

async function handleConfirmReceipt(orderNo = receiptOrderNo.value, role = receiptRole.value) {
  receiptOrderNo.value = orderNo || ''
  receiptRole.value = role || 'CONSUMER'
  if (!receiptOrderNo.value.trim()) {
    receiptError.value = '请输入订单号'
    return
  }
  receiptLoading.value = true
  receiptError.value = ''
  receiptResult.value = null
  receiptRaw.value = ''
  try {
    let token = result.value?.token
    if (receiptRole.value !== 'CONSUMER') {
      const { data } = await getMockToken(receiptRole.value)
      token = data?.data?.token
    }
    const { data } = await confirmReceipt(token, receiptOrderNo.value.trim())
    receiptRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      receiptResult.value = data.data
    } else {
      receiptError.value = `${data.code} · ${data.message}`
    }
  } catch (e) {
    const body = e.response?.data
    receiptError.value = body ? `${body.code} · ${body.message}` : e.message
    receiptRaw.value = JSON.stringify(body || { error: e.message }, null, 2)
  } finally {
    receiptLoading.value = false
  }
}

async function handleStatusLog(orderNo = statusLogOrderNo.value, tokenRole = statusLogTokenRole.value) {
  statusLogOrderNo.value = orderNo || ''
  statusLogTokenRole.value = tokenRole || 'HQ'
  if (!statusLogOrderNo.value.trim()) {
    statusLogError.value = '请输入订单号'
    return
  }
  statusLogLoading.value = true
  statusLogError.value = ''
  statusLogResult.value = null
  statusLogRaw.value = ''
  try {
    let token = result.value?.token
    if (statusLogTokenRole.value === 'HQ') {
      const { data } = await getMockToken('HQ')
      token = data?.data?.token
    }
    const { data } = await getOrderStatusLog(token, statusLogOrderNo.value.trim())
    statusLogRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      statusLogResult.value = data.data
    } else {
      statusLogError.value = `${data.code} · ${data.message}`
    }
  } catch (e) {
    const body = e.response?.data
    statusLogError.value = body ? `${body.code} · ${body.message}` : e.message
    statusLogRaw.value = JSON.stringify(body || { error: e.message }, null, 2)
  } finally {
    statusLogLoading.value = false
  }
}

async function preparePaymentOrder() {
  const { data: tokenData } = await getMockToken('CONSUMER', 'U202612220001')
  const token = tokenData?.data?.token
  const key = 'cb-ord-' + Date.now() + '-' + Math.floor(Math.random() * 1000)
  const { data: created } = await createOrder(token, {
    warehouseId: '1001',
    items: [{ skuId: 'SKU-1001-01', qty: 1 }],
    address: { receiver: '张先生', phone: '138****8888', detail: '深圳市南山区科技园南区 A1 栋 1001' }
  }, key)
  if (created.code !== 0) throw new Error(`下单失败 ${created.code} · ${created.message}`)
  const orderNo = created.data.orderNo
  const { data: paid } = await payOrder(token, orderNo)
  if (paid.code !== 0) throw new Error(`发起支付失败 ${paid.code} · ${paid.message}`)
  callbackOrderNo.value = orderNo
  callbackPayNo.value = paid.data.payNo
  callbackAmount.value = paid.data.payAmount || created.data.payAmount
  callbackResult.value = 'SUCCESS'
  return { token, orderNo, payNo: paid.data.payNo }
}

async function handlePaymentCallback(scenario = callbackScenario.value, autoPrepare = false) {
  callbackScenario.value = scenario
  callbackLoading.value = true
  callbackError.value = ''
  callbackDone.value = ''
  callbackRaw.value = ''
  try {
    if (autoPrepare || !callbackPayNo.value.trim() || !callbackOrderNo.value.trim()) {
      await preparePaymentOrder()
    }
    const result = scenario === 'FAIL' ? 'FAIL' : callbackResult.value
    const baseAmount = callbackAmount.value
    let signAmount = baseAmount
    let sendAmount = baseAmount
    let ts = String(Math.floor(Date.now() / 1000))
    let signMode = 'VALID'
    if (scenario === 'INVALID_SIGN') signMode = 'TAMPERED'
    if (scenario === 'EXPIRED_TS') ts = String(Math.floor(Date.now() / 1000) - 900)
    if (scenario === 'AMOUNT_MISMATCH') sendAmount = '1.00'

    const { data: signData } = await getCallbackSign(callbackPayNo.value, callbackOrderNo.value, result, signAmount, ts)
    let sign = signData?.data?.sign
    if (signMode === 'TAMPERED') sign = '0000' + sign.slice(4)

    const body = {
      payNo: callbackPayNo.value,
      orderNo: callbackOrderNo.value,
      result,
      amount: sendAmount,
      paidAt: '2026-12-22 15:40:00'
    }
    const { data } = await sendPaymentCallback(body, sign, ts)
    callbackRaw.value = JSON.stringify(data, null, 2)
    if (data.code !== 0) {
      callbackError.value = `${data.code} · ${data.message}`
      return
    }
    const { data: tokenData } = await getMockToken('CONSUMER', 'U202612220001')
    const { data: detail } = await getOrderDetail(tokenData?.data?.token, callbackOrderNo.value)
    const { data: hqToken } = await getMockToken('HQ')
    const { data: log } = await getOrderStatusLog(hqToken?.data?.token, callbackOrderNo.value)
    callbackDone.value = `回调已受理（固定成功响应）· 场景 ${scenario} · 订单当前状态 ${detail?.data?.statusText || detail?.data?.status || '—'} · 状态日志 ${log?.data?.total ?? 0} 条`
    callbackRaw.value = JSON.stringify({
      callbackResponse: data,
      orderDetail: detail?.data,
      statusLog: log?.data
    }, null, 2)
  } catch (e) {
    const body = e.response?.data
    callbackError.value = body ? `${body.code} · ${body.message}` : e.message
    callbackRaw.value = JSON.stringify(body || { error: e.message }, null, 2)
  } finally {
    callbackLoading.value = false
  }
}

async function prepareRefundCase() {
  const cToken = (await getMockToken('CONSUMER', 'U202612220001')).data?.data?.token
  const rToken = (await getMockToken('RIDER')).data?.data?.token

  // 1) 样例 905 自带退款仲裁单 + 3 笔清分与分账排期，可直接触发 V2 分账回退
  const d905 = (await getOrderDetail(cToken, 'O202612220000905')).data?.data
  if (d905?.status === 'REFUNDING') {
    refundCallbackNo.value = 'R202612220000905'
    refundCallbackOrderNo.value = 'O202612220000905'
    refundCallbackAmount.value = '29.90'
    return { note: '样例 905（含 3 笔分账排期）' }
  }

  // 2) 样例 904 签收后退款：签收生成清分记账与分账排期，再申请退款
  const d904 = (await getOrderDetail(cToken, 'O202612220000904')).data?.data
  if (d904?.status === 'DELIVERING' || d904?.status === 'COMPLETED') {
    if (d904.status === 'DELIVERING') {
      const receipt = (await confirmReceipt(rToken, 'O202612220000904')).data
      if (receipt.code !== 0) throw new Error(`签收失败 ${receipt.code} · ${receipt.message}`)
    }
    const applied = (await refundOrder(cToken, 'O202612220000904', { reason: '退款回调联调' })).data
    if (applied.code === 0) {
      refundCallbackNo.value = applied.data.refundNo
      refundCallbackOrderNo.value = 'O202612220000904'
      refundCallbackAmount.value = applied.data.amount
      return { note: '样例 904 签收→退款（含 3 笔分账排期）' }
    }
  }

  // 3) 样例 903 已完成订单直接申请退款（无分账排期，回退 0 笔）
  const applied903 = (await refundOrder(cToken, 'O202612220000903', { reason: '退款回调联调' })).data
  if (applied903.code === 0) {
    refundCallbackNo.value = applied903.data.refundNo
    refundCallbackOrderNo.value = 'O202612220000903'
    refundCallbackAmount.value = applied903.data.amount
    return { note: '样例 903 已完成→退款（无分账排期）' }
  }

  // 4) 兜底：造新单 → 支付回调 → 申请退款
  const key = 'rc-ord-' + Date.now() + '-' + Math.floor(Math.random() * 1000)
  const created = (await createOrder(cToken, {
    warehouseId: '1001',
    items: [{ skuId: 'SKU-1001-01', qty: 1 }],
    address: { receiver: '张先生', phone: '138****8888', detail: '深圳市南山区科技园南区 A1 栋 1001' }
  }, key)).data
  if (created.code !== 0) throw new Error(`下单失败 ${created.code} · ${created.message}`)
  const orderNo = created.data.orderNo
  const paid = (await payOrder(cToken, orderNo)).data
  if (paid.code !== 0) throw new Error(`发起支付失败 ${paid.code} · ${paid.message}`)
  const payAmount = created.data.payAmount
  const ps = (await getCallbackSign(paid.data.payNo, orderNo, 'SUCCESS', payAmount)).data?.data
  await sendPaymentCallback({ payNo: paid.data.payNo, orderNo, result: 'SUCCESS', amount: payAmount }, ps.sign, ps.timestamp)
  const applied = (await refundOrder(cToken, orderNo, { reason: '退款回调联调' })).data
  if (applied.code !== 0) throw new Error(`申请退款失败 ${applied.code} · ${applied.message}`)
  refundCallbackNo.value = applied.data.refundNo
  refundCallbackOrderNo.value = orderNo
  refundCallbackAmount.value = applied.data.amount
  return { note: `新造订单 ${orderNo} → 支付 → 退款` }
}

async function handleRefundCallback(scenario = refundCallbackScenario.value, autoPrepare = false) {
  refundCallbackScenario.value = scenario
  refundCallbackLoading.value = true
  refundCallbackError.value = ''
  refundCallbackDone.value = ''
  refundCallbackRaw.value = ''
  try {
    let prepareNote = ''
    if (autoPrepare || !refundCallbackNo.value.trim() || !refundCallbackOrderNo.value.trim()) {
      prepareNote = (await prepareRefundCase()).note
    }
    const result = scenario === 'FAIL' ? 'FAIL' : refundCallbackResult.value
    let signAmount = refundCallbackAmount.value
    let sendAmount = refundCallbackAmount.value
    let ts = String(Math.floor(Date.now() / 1000))
    let sign = ''
    if (scenario === 'EXPIRED_TS') ts = String(Math.floor(Date.now() / 1000) - 900)
    if (scenario === 'AMOUNT_MISMATCH') sendAmount = '1.00'
    if (scenario === 'PAYMENT_SIGN_REPLAY') {
      const ps = (await getCallbackSign(refundCallbackNo.value, refundCallbackOrderNo.value, result, signAmount, ts)).data?.data
      sign = ps.sign
      refundCallbackSign.value = sign
      refundCallbackTs.value = ts
    } else {
      const sd = (await getRefundCallbackSign(refundCallbackNo.value, refundCallbackOrderNo.value, result, signAmount, ts)).data?.data
      sign = sd.sign
      if (scenario === 'INVALID_SIGN') sign = '0000' + sign.slice(4)
      refundCallbackSign.value = sign
      refundCallbackTs.value = ts
    }
    refundCallbackResult.value = result
    const body = {
      refundNo: refundCallbackNo.value,
      orderNo: refundCallbackOrderNo.value,
      result,
      amount: sendAmount
    }
    const { data } = await sendRefundCallback(body, sign, ts)
    if (data.code !== 0) {
      refundCallbackError.value = `${data.code} · ${data.message}`
      refundCallbackRaw.value = JSON.stringify(data, null, 2)
      return
    }
    const cToken = (await getMockToken('CONSUMER', 'U202612220001')).data?.data?.token
    const hqToken = (await getMockToken('HQ')).data?.data?.token
    const { data: detail } = await getOrderDetail(cToken, refundCallbackOrderNo.value)
    const { data: log } = await getOrderStatusLog(hqToken, refundCallbackOrderNo.value)
    refundCallbackDone.value = `回调已受理（固定成功响应）· 场景 ${scenario}${prepareNote ? ' · ' + prepareNote : ''} · 订单状态 ${detail?.data?.statusText || detail?.data?.status || '—'} · 状态日志 ${log?.data?.total ?? 0} 条`
    refundCallbackRaw.value = JSON.stringify({
      callbackResponse: data,
      orderDetail: detail?.data,
      statusLog: log?.data
    }, null, 2)
  } catch (e) {
    const body = e.response?.data
    refundCallbackError.value = body ? `${body.code} · ${body.message}` : e.message
    refundCallbackRaw.value = JSON.stringify(body || { error: e.message }, null, 2)
  } finally {
    refundCallbackLoading.value = false
  }
}

const DELIVERY_SCENARIOS = {
  normal: { orderNo: 'O202612220000902', provider: '', fail: '', role: 'HQ' },
  failover: { orderNo: 'O202612220000901', provider: '', fail: 'PRIMARY', role: 'HQ' },
  allFail: { orderNo: 'O202612220000904', provider: '', fail: 'ALL', role: 'HQ' },
  pinnedFail: { orderNo: 'O202612220000906', provider: 'PAOTUI-A', fail: 'PRIMARY', role: 'HQ' },
  duplicate: { orderNo: 'O202612220000902', provider: '', fail: '', role: 'HQ' },
  forbidden: { orderNo: 'O202612220000902', provider: '', fail: '', role: 'CONSUMER' }
}

async function handleCreateDelivery(scenario = null) {
  if (scenario) {
    const s = DELIVERY_SCENARIOS[scenario]
    deliveryOrderNo.value = s.orderNo
    deliveryProvider.value = s.provider
    deliveryFailProvider.value = s.fail
    deliveryRole.value = s.role
  }
  deliveryLoading.value = true
  deliveryError.value = ''
  deliveryResult.value = null
  deliveryRaw.value = ''
  try {
    let pickup, delivery
    try {
      pickup = JSON.parse(deliveryPickupJson.value)
      delivery = JSON.parse(deliveryDropJson.value)
    } catch (e) {
      throw new Error('地址 JSON 格式错误：' + e.message)
    }
    const { data: tokenData } = await getMockToken(deliveryRole.value, 'U202612220001')
    const payload = {
      orderNo: deliveryOrderNo.value.trim(),
      pickupAddress: pickup,
      deliveryAddress: delivery
    }
    if (deliveryProvider.value) payload.provider = deliveryProvider.value
    const { data } = await createDelivery(tokenData?.data?.token, payload, deliveryFailProvider.value)
    deliveryRaw.value = JSON.stringify(data, null, 2)
    deliveryResult.value = data.data
  } catch (e) {
    const body = e.response?.data
    deliveryError.value = body ? `${body.code} · ${body.message}` : e.message
    deliveryRaw.value = JSON.stringify(body || { error: e.message }, null, 2)
  } finally {
    deliveryLoading.value = false
  }
}

const TRACK_SCENARIOS = {
  delivering: { deliveryNo: 'D202612220000904', role: 'CONSUMER' },
  waiting: { deliveryNo: 'D202612220000902', role: 'CONSUMER' },
  signed: { deliveryNo: 'D202612220000903', role: 'CONSUMER' },
  forbidden: { deliveryNo: 'D202612220000904', role: 'HQ' },
  notFound: { deliveryNo: 'D-NOT-EXIST', role: 'CONSUMER' }
}

async function handleDeliveryTrack(scenario = null) {
  if (scenario) {
    const s = TRACK_SCENARIOS[scenario]
    trackDeliveryNo.value = s.deliveryNo
    trackRole.value = s.role
  }
  trackLoading.value = true
  trackError.value = ''
  trackResult.value = null
  trackRaw.value = ''
  try {
    const { data: tokenData } = await getMockToken(trackRole.value, 'U202612220001')
    const { data } = await getDeliveryTrack(tokenData?.data?.token, trackDeliveryNo.value.trim())
    trackRaw.value = JSON.stringify(data, null, 2)
    trackResult.value = data.data
  } catch (e) {
    const body = e.response?.data
    trackError.value = body ? `${body.code} · ${body.message}` : e.message
    trackRaw.value = JSON.stringify(body || { error: e.message }, null, 2)
  } finally {
    trackLoading.value = false
  }
}

const TIP_SCENARIOS = {
  normal: { deliveryNo: 'D202612220000902', amount: '2.00', role: 'HQ', key: '' },
  idempotent: { deliveryNo: 'D202612220000902', amount: '2.00', role: 'HQ', key: 'tip-idem-902-001' },
  limit: { deliveryNo: 'D202612220000902', amount: '5.00', role: 'HQ', key: '' },
  amountOut: { deliveryNo: 'D202612220000902', amount: '9.99', role: 'HQ', key: '' },
  badAmount: { deliveryNo: 'D202612220000902', amount: 'abc', role: 'HQ', key: '' },
  signed: { deliveryNo: 'D202612220000903', amount: '2.00', role: 'HQ', key: '' },
  notFound: { deliveryNo: 'D-NOT-EXIST', amount: '2.00', role: 'HQ', key: '' },
  forbidden: { deliveryNo: 'D202612220000902', amount: '2.00', role: 'CONSUMER', key: '' },
  unauth: { deliveryNo: 'D202612220000902', amount: '2.00', role: '', key: '' }
}

async function callDeliveryTipOnce(token, deliveryNo, amount, key) {
  try {
    const { data } = await addDeliveryTip(token, deliveryNo, amount, key)
    return { ok: data.code === 0, data }
  } catch (e) {
    const body = e.response?.data
    return { ok: false, data: body || { error: e.message }, status: e.response?.status }
  }
}

function tipErrorMessage(data) {
  return data?.code ? `${data.code} · ${data.message}` : (data?.error || '请求失败')
}

async function handleDeliveryTip(scenario = null) {
  if (scenario) {
    const s = TIP_SCENARIOS[scenario]
    tipDeliveryNo.value = s.deliveryNo
    tipAmount.value = s.amount
    tipRole.value = s.role
    tipKey.value = s.key
  }
  tipLoading.value = true
  tipError.value = ''
  tipDone.value = ''
  tipRaw.value = ''
  try {
    const token = tipRole.value
      ? (await getMockToken(tipRole.value, 'HQ-0001')).data?.data?.token
      : ''
    const deliveryNo = tipDeliveryNo.value.trim()
    const amount = tipAmount.value.trim()
    const key = tipKey.value.trim()
    if (scenario === 'idempotent' && key) {
      const first = await callDeliveryTipOnce(token, deliveryNo, amount, key)
      const second = await callDeliveryTipOnce(token, deliveryNo, amount, key)
      tipRaw.value = JSON.stringify([first.data, second.data], null, 2)
      if (first.ok && second.ok) {
        tipDone.value = `两次调用均成功，持久化幂等键 ${key} 生效，小费仅累加一次（¥${amount}）`
      } else {
        tipError.value = tipErrorMessage(first.ok ? second.data : first.data)
      }
    } else if (scenario === 'limit') {
      const responses = []
      let denied = null
      for (let i = 0; i < 5; i++) {
        const r = await callDeliveryTipOnce(token, deliveryNo, amount, '')
        responses.push(r.data)
        if (!r.ok) { denied = r.data; break }
      }
      tipRaw.value = JSON.stringify(responses, null, 2)
      if (denied) {
        tipDone.value = `已触发累计小费上限保护：${tipErrorMessage(denied)}（共 ${responses.length} 次调用）`
      } else {
        tipDone.value = `连续 ${responses.length} 次加价均成功，继续调用将触发累计上限保护`
      }
    } else {
      const r = await callDeliveryTipOnce(token, deliveryNo, amount, key)
      tipRaw.value = JSON.stringify(r.data, null, 2)
      if (r.ok) {
        tipDone.value = `加价成功 · 追加小费 ¥${amount}（单次 ¥0.01–¥5.00，单笔累计上限 ¥20.00）`
      } else {
        tipError.value = tipErrorMessage(r.data)
      }
    }
  } finally {
    tipLoading.value = false
  }
}

const ESC_SCENARIOS = {
  voiceCall: { deliveryNo: 'D202612220000902', action: 'VOICE_CALL', reason: 'WAREHOUSE_TIMEOUT', role: 'HQ', key: '', failProvider: '' },
  addTip: { deliveryNo: 'D202612220000902', action: 'ADD_TIP', reason: 'RIDER_TIMEOUT', role: 'HQ', key: '', failProvider: '' },
  switchProvider: { deliveryNo: 'D202612220000902', action: 'SWITCH_PROVIDER', reason: 'RIDER_TIMEOUT', role: 'HQ', key: '', failProvider: '' },
  switchAgain: { deliveryNo: 'D202612220000902', action: 'SWITCH_PROVIDER', reason: 'RIDER_TIMEOUT', role: 'HQ', key: '', failProvider: '' },
  switchFail: { deliveryNo: 'D202612220000902', action: 'SWITCH_PROVIDER', reason: 'RIDER_TIMEOUT', role: 'HQ', key: '', failProvider: 'PAOTUI-B' },
  idempotent: { deliveryNo: 'D202612220000902', action: 'VOICE_CALL', reason: 'WAREHOUSE_TIMEOUT', role: 'HQ', key: 'esc-idem-902-001', failProvider: '' },
  mismatch: { deliveryNo: 'D202612220000902', action: 'VOICE_CALL', reason: 'RIDER_TIMEOUT', role: 'HQ', key: '', failProvider: '' },
  badAction: { deliveryNo: 'D202612220000902', action: 'UNKNOWN', reason: 'RIDER_TIMEOUT', role: 'HQ', key: '', failProvider: '' },
  signed: { deliveryNo: 'D202612220000903', action: 'VOICE_CALL', reason: 'WAREHOUSE_TIMEOUT', role: 'HQ', key: '', failProvider: '' },
  notFound: { deliveryNo: 'D-NOT-EXIST', action: 'VOICE_CALL', reason: 'WAREHOUSE_TIMEOUT', role: 'HQ', key: '', failProvider: '' },
  forbidden: { deliveryNo: 'D202612220000902', action: 'VOICE_CALL', reason: 'WAREHOUSE_TIMEOUT', role: 'CONSUMER', key: '', failProvider: '' },
  unauth: { deliveryNo: 'D202612220000902', action: 'VOICE_CALL', reason: 'WAREHOUSE_TIMEOUT', role: '', key: '', failProvider: '' }
}

async function callEscalateOnce(token, deliveryNo, data, key, failProvider) {
  try {
    const { data: resp } = await escalateDelivery(token, deliveryNo, data, key, failProvider)
    return { ok: resp.code === 0, data: resp }
  } catch (e) {
    const body = e.response?.data
    return { ok: false, data: body || { error: e.message }, status: e.response?.status }
  }
}

async function handleEscalate(scenario = null) {
  if (scenario) {
    const s = ESC_SCENARIOS[scenario]
    escDeliveryNo.value = s.deliveryNo
    escAction.value = s.action
    escReason.value = s.reason
    escRole.value = s.role
    escKey.value = s.key
    escFailProvider.value = s.failProvider
  }
  escLoading.value = true
  escError.value = ''
  escDone.value = ''
  escRaw.value = ''
  try {
    const token = escRole.value
      ? (await getMockToken(escRole.value, 'HQ-0001')).data?.data?.token
      : ''
    const deliveryNo = escDeliveryNo.value.trim()
    const data = { action: escAction.value, reason: escReason.value }
    const key = escKey.value.trim()
    const failProvider = escFailProvider.value
    if (scenario === 'idempotent' && key) {
      const first = await callEscalateOnce(token, deliveryNo, data, key, failProvider)
      const second = await callEscalateOnce(token, deliveryNo, data, key, failProvider)
      escRaw.value = JSON.stringify([first.data, second.data], null, 2)
      if (first.ok && second.ok) {
        escDone.value = `两次调用均成功，幂等键 ${key} 生效，治理动作仅执行一次`
      } else {
        escError.value = tipErrorMessage(first.ok ? second.data : first.data)
      }
    } else if (scenario === 'switchAgain') {
      const first = await callEscalateOnce(token, deliveryNo, data, key, failProvider)
      const second = await callEscalateOnce(token, deliveryNo, data, key, failProvider)
      escRaw.value = JSON.stringify([first.data, second.data], null, 2)
      if (first.ok && !second.ok) {
        escDone.value = `首次切换 PAOTUI-A → PAOTUI-B 成功；再次切换触发保护：${tipErrorMessage(second.data)}`
      } else {
        escError.value = tipErrorMessage(second.ok ? first.data : (first.ok ? second.data : first.data))
      }
    } else {
      const r = await callEscalateOnce(token, deliveryNo, data, key, failProvider)
      escRaw.value = JSON.stringify(r.data, null, 2)
      if (r.ok) {
        const desc = {
          AUTO_CHECK: r.data.data?.actions?.join('、') || '当前没有待执行动作',
          VOICE_CALL: '仓库接单超时 → 语音外呼（MOCK_DIALED）',
          ADD_TIP: '骑手发单超时 → 配置中心金额追加小费（¥2.00）',
          SWITCH_PROVIDER: '骑手发单超时 → 切换备用运力重发（PAOTUI-A → PAOTUI-B）'
        }[data.action] || data.action
        escDone.value = `治理成功 · ${desc}`
      } else {
        escError.value = tipErrorMessage(r.data)
      }
    }
  } finally {
    escLoading.value = false
  }
}

const DC_SCENARIOS = {
  accepted: { deliveryNo: 'D202612220000902', status: 'ACCEPTED', occurredAt: '', lng: '113.950', lat: '22.540', mode: 'valid' },
  picked: { deliveryNo: 'D202612220000902', status: 'PICKED', occurredAt: '', lng: '113.955', lat: '22.537', mode: 'valid' },
  delivering: { deliveryNo: 'D202612220000902', status: 'DELIVERING', occurredAt: '', lng: '113.960', lat: '22.534', mode: 'valid' },
  signed: { deliveryNo: 'D202612220000902', status: 'SIGNED', occurredAt: '', lng: '113.964', lat: '22.532', mode: 'valid' },
  fullFlow: { deliveryNo: 'D202612220000902', status: 'ACCEPTED', occurredAt: '', lng: '113.950', lat: '22.540', mode: 'fullFlow' },
  duplicate: { deliveryNo: 'D202612220000902', status: 'ACCEPTED', occurredAt: '', lng: '113.950', lat: '22.540', mode: 'duplicate' },
  invalidSign: { deliveryNo: 'D202612220000902', status: 'ACCEPTED', occurredAt: '', lng: '113.950', lat: '22.540', mode: 'invalidSign' },
  expiredTs: { deliveryNo: 'D202612220000902', status: 'ACCEPTED', occurredAt: '', lng: '113.950', lat: '22.540', mode: 'expiredTs' },
  replayPaySign: { deliveryNo: 'D202612220000902', status: 'ACCEPTED', occurredAt: '', lng: '113.950', lat: '22.540', mode: 'replayPaySign' },
  stateConflict: { deliveryNo: 'D202612220000903', status: 'DELIVERING', occurredAt: '', lng: '113.960', lat: '22.534', mode: 'valid' },
  notFound: { deliveryNo: 'D-NOT-EXIST', status: 'ACCEPTED', occurredAt: '', lng: '113.950', lat: '22.540', mode: 'valid' },
  cancelled: { deliveryNo: 'D202612220000904', status: 'CANCELLED', occurredAt: '', lng: '', lat: '', mode: 'valid' }
}

async function sendDeliveryCallbackOnce(cfg) {
  const body = { deliveryNo: cfg.deliveryNo, status: cfg.status }
  if (cfg.occurredAt) body.occurredAt = cfg.occurredAt
  const location = cfg.lng && cfg.lat ? { lng: Number(cfg.lng), lat: Number(cfg.lat) } : null
  if (location) body.location = location
  const signLng = location ? String(location.lng) : ''
  const signLat = location ? String(location.lat) : ''
  const nowSec = Math.floor(Date.now() / 1000)
  let sign
  let timestamp = String(nowSec)
  try {
    if (cfg.mode === 'invalidSign') {
      sign = 'deadbeef'.repeat(8)
    } else if (cfg.mode === 'replayPaySign') {
      const { data } = await getCallbackSign('P-DEMO-001', 'O-DEMO-001', 'SUCCESS', '1.00')
      sign = data?.data?.sign
      timestamp = data?.data?.timestamp || timestamp
    } else {
      const ts = cfg.mode === 'expiredTs' ? String(nowSec - 600) : undefined
      const { data } = await getDeliveryCallbackSign(cfg.deliveryNo, cfg.status, cfg.occurredAt,
        signLng, signLat, ts)
      sign = data?.data?.sign
      timestamp = data?.data?.timestamp || timestamp
    }
    const { data } = await sendDeliveryCallback(body, sign, timestamp)
    return { body, sign, timestamp, response: data }
  } catch (e) {
    const errBody = e.response?.data
    return { body, sign, timestamp, response: errBody || { error: e.message } }
  }
}

async function handleDeliveryCallback(scenario = null) {
  if (scenario) {
    const s = DC_SCENARIOS[scenario]
    dcDeliveryNo.value = s.deliveryNo
    dcStatus.value = s.status
    dcOccurredAt.value = s.occurredAt
    dcLng.value = s.lng
    dcLat.value = s.lat
  }
  dcLoading.value = true
  dcError.value = ''
  dcDone.value = ''
  dcRaw.value = ''
  try {
    const base = {
      deliveryNo: dcDeliveryNo.value.trim(),
      status: dcStatus.value,
      occurredAt: dcOccurredAt.value.trim(),
      lng: dcLng.value.trim(),
      lat: dcLat.value.trim()
    }
    if (scenario === 'fullFlow') {
      const steps = ['ACCEPTED', 'PICKED', 'DELIVERING', 'SIGNED']
      const points = [['113.950', '22.540'], ['113.955', '22.537'], ['113.960', '22.534'], ['113.964', '22.532']]
      const results = []
      for (let i = 0; i < steps.length; i++) {
        results.push(await sendDeliveryCallbackOnce({ ...base, status: steps[i], lng: points[i][0], lat: points[i][1], mode: 'valid' }))
      }
      dcRaw.value = JSON.stringify(results, null, 2)
      dcDone.value = '已依次回调 ACCEPTED → PICKED → DELIVERING → SIGNED；SIGNED 驱动订单 COMPLETED 并按快照 20:5:75 触发清分记账'
    } else if (scenario === 'duplicate') {
      const cfg = { ...base, mode: 'valid' }
      const first = await sendDeliveryCallbackOnce(cfg)
      const second = await sendDeliveryCallbackOnce(cfg)
      dcRaw.value = JSON.stringify([first, second], null, 2)
      dcDone.value = '两次相同回调均返回固定成功；第二次因幂等键重复被忽略（t_callback_log 状态 IGNORED）'
    } else {
      const mode = scenario ? DC_SCENARIOS[scenario].mode : 'valid'
      const result = await sendDeliveryCallbackOnce({ ...base, mode })
      dcRaw.value = JSON.stringify(result, null, 2)
      if (result.response?.code === 0) {
        dcDone.value = `回调已受理（固定成功响应）· ${result.body.deliveryNo} / ${result.body.status}；验签、幂等与业务处理结果见 t_callback_log，SIGNED 会驱动订单完成并触发清分`
      } else {
        dcError.value = tipErrorMessage(result.response)
      }
    }
  } finally {
    dcLoading.value = false
  }
}

const SL_SCENARIOS = {
  all: { role: 'HQ', partyType: '', partyId: '', periodStart: '', periodEnd: '', page: '1', pageSize: '20' },
  warehouse: { role: 'HQ', partyType: 'WAREHOUSE', partyId: '', periodStart: '', periodEnd: '', page: '1', pageSize: '20' },
  market: { role: 'HQ', partyType: 'MARKET', partyId: '', periodStart: '', periodEnd: '', page: '1', pageSize: '20' },
  hq: { role: 'HQ', partyType: 'HQ', partyId: '', periodStart: '', periodEnd: '', page: '1', pageSize: '20' },
  partyId: { role: 'HQ', partyType: '', partyId: 'WH-1001', periodStart: '', periodEnd: '', page: '1', pageSize: '20' },
  period: { role: 'HQ', partyType: '', partyId: '', periodStart: '2026-12', periodEnd: '2026-12', page: '1', pageSize: '20' },
  paged: { role: 'HQ', partyType: '', partyId: '', periodStart: '', periodEnd: '', page: '1', pageSize: '2' },
  noToken: { role: '', partyType: '', partyId: '', periodStart: '', periodEnd: '', page: '1', pageSize: '20' },
  consumer: { role: 'CONSUMER', partyType: '', partyId: '', periodStart: '', periodEnd: '', page: '1', pageSize: '20' },
  badType: { role: 'HQ', partyType: 'INVALID', partyId: '', periodStart: '', periodEnd: '', page: '1', pageSize: '20' },
  badPeriod: { role: 'HQ', partyType: '', partyId: '', periodStart: '2026-13', periodEnd: '', page: '1', pageSize: '20' },
  reversedPeriod: { role: 'HQ', partyType: '', partyId: '', periodStart: '2026-12', periodEnd: '2026-11', page: '1', pageSize: '20' },
  badPageSize: { role: 'HQ', partyType: '', partyId: '', periodStart: '', periodEnd: '', page: '1', pageSize: '101' }
}

async function handleSettlementLedger(scenario = null) {
  if (scenario) {
    const s = SL_SCENARIOS[scenario]
    slRole.value = s.role
    slPartyType.value = s.partyType
    slPartyId.value = s.partyId
    slPeriodStart.value = s.periodStart
    slPeriodEnd.value = s.periodEnd
    slPage.value = s.page
    slPageSize.value = s.pageSize
  }
  slLoading.value = true
  slError.value = ''
  slDone.value = ''
  slRaw.value = ''
  try {
    const token = slRole.value
      ? (await getMockToken(slRole.value, slRole.value === 'HQ' ? 'HQ-0001' : 'U202612220001')).data?.data?.token
      : ''
    const params = {}
    if (slPartyType.value.trim()) params.partyType = slPartyType.value.trim()
    if (slPartyId.value.trim()) params.partyId = slPartyId.value.trim()
    if (slPeriodStart.value.trim()) params.periodStart = slPeriodStart.value.trim()
    if (slPeriodEnd.value.trim()) params.periodEnd = slPeriodEnd.value.trim()
    if (slPage.value.trim()) params.page = slPage.value.trim()
    if (slPageSize.value.trim()) params.pageSize = slPageSize.value.trim()
    const { data } = await getSettlementLedger(token, params)
    slRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      const list = data.data?.list || []
      const total = data.data?.total || 0
      const sum = list.reduce((acc, item) => acc + Number(item.amount || 0), 0)
      const rolled = list.filter(item => item.status === 'ROLLBACKED').length
      slDone.value = `共 ${total} 条清分流水，当前页 ${list.length} 条，本页金额合计 ¥${sum.toFixed(2)}（按订单快照 20:5:75 固化比例）${rolled ? `，含 ${rolled} 条已冲销 ROLLBACKED` : ''}`
    } else {
      slError.value = tipErrorMessage(data)
    }
  } catch (e) {
    slError.value = tipErrorMessage(e?.response?.data) || e.message
  } finally {
    slLoading.value = false
  }
}

const SS_SCENARIOS = {
  all: { role: 'HQ', period: '', partyType: '', partyId: '', status: '' },
  period: { role: 'HQ', period: '2026-12', partyType: '', partyId: '', status: '' },
  warehouse: { role: 'HQ', period: '', partyType: 'WAREHOUSE', partyId: '', status: '' },
  ledgered: { role: 'HQ', period: '', partyType: '', partyId: '', status: 'LEDGERED' },
  rollbacked: { role: 'HQ', period: '', partyType: '', partyId: '', status: 'ROLLBACKED' },
  partyId: { role: 'HQ', period: '', partyType: '', partyId: 'WH-1001', status: '' },
  noMatch: { role: 'HQ', period: '2025-01', partyType: '', partyId: '', status: '' },
  noToken: { role: '', period: '', partyType: '', partyId: '', status: '' },
  consumer: { role: 'CONSUMER', period: '', partyType: '', partyId: '', status: '' },
  badPeriod: { role: 'HQ', period: '2026-13', partyType: '', partyId: '', status: '' },
  badType: { role: 'HQ', period: '', partyType: 'INVALID', partyId: '', status: '' },
  badStatus: { role: 'HQ', period: '', partyType: '', partyId: '', status: 'UNKNOWN' }
}

async function handleSettlementSummary(scenario = null) {
  if (scenario) {
    const s = SS_SCENARIOS[scenario]
    ssRole.value = s.role
    ssPeriod.value = s.period
    ssPartyType.value = s.partyType
    ssPartyId.value = s.partyId
    ssStatus.value = s.status
  }
  ssLoading.value = true
  ssError.value = ''
  ssDone.value = ''
  ssRaw.value = ''
  try {
    const token = ssRole.value
      ? (await getMockToken(ssRole.value, ssRole.value === 'HQ' ? 'HQ-0001' : 'U202612220001')).data?.data?.token
      : ''
    const params = {}
    if (ssPeriod.value.trim()) params.period = ssPeriod.value.trim()
    if (ssPartyType.value.trim()) params.partyType = ssPartyType.value.trim()
    if (ssPartyId.value.trim()) params.partyId = ssPartyId.value.trim()
    if (ssStatus.value.trim()) params.status = ssStatus.value.trim()
    const { data } = await getSettlementSummary(token, params)
    ssRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      const d = data.data
      ssDone.value = `汇总 ${d.totalCount} 条流水 / ${d.orderCount} 笔订单，有效记账 ¥${d.ledgeredAmount}，冲销 ¥${d.rollbackedAmount}，净额 ¥${d.netAmount}，全库已核对 ${d.reconciliation.checkedOrders} 单，差异 ${d.reconciliation.mismatchCount} 单；按主体 ${d.byParty.length} 组、按账期 ${d.byPeriod.length} 组`
    } else {
      ssError.value = tipErrorMessage(data)
    }
  } catch (e) {
    ssError.value = tipErrorMessage(e?.response?.data) || e.message
  } finally {
    ssLoading.value = false
  }
}

const ST_SCENARIOS = {
  all: { role: 'HQ', period: '', partyId: '', page: '1', pageSize: '20' },
  period: { role: 'HQ', period: '2026-12', partyId: '', page: '1', pageSize: '20' },
  warehouse: { role: 'HQ', period: '', partyId: 'WH-1001', page: '1', pageSize: '20' },
  paged: { role: 'HQ', period: '', partyId: '', page: '1', pageSize: '2' },
  noMatch: { role: 'HQ', period: '2025-01', partyId: '', page: '1', pageSize: '20' },
  noToken: { role: '', period: '', partyId: '', page: '1', pageSize: '20' },
  consumer: { role: 'CONSUMER', period: '', partyId: '', page: '1', pageSize: '20' },
  badPeriod: { role: 'HQ', period: '2026-13', partyId: '', page: '1', pageSize: '20' },
  badPageSize: { role: 'HQ', period: '', partyId: '', page: '1', pageSize: '101' }
}

async function handleSettlementStatements(scenario = null) {
  if (scenario) {
    const s = ST_SCENARIOS[scenario]
    stRole.value = s.role
    stPeriod.value = s.period
    stPartyId.value = s.partyId
    stPage.value = s.page
    stPageSize.value = s.pageSize
  }
  stLoading.value = true
  stError.value = ''
  stDone.value = ''
  stRaw.value = ''
  try {
    const token = stRole.value
      ? (await getMockToken(stRole.value, stRole.value === 'HQ' ? 'HQ-0001' : 'U202612220001')).data?.data?.token
      : ''
    const params = {}
    if (stPeriod.value.trim()) params.period = stPeriod.value.trim()
    if (stPartyId.value.trim()) params.partyId = stPartyId.value.trim()
    if (stPage.value.trim()) params.page = stPage.value.trim()
    if (stPageSize.value.trim()) params.pageSize = stPageSize.value.trim()
    const { data } = await getSettlementStatements(token, params)
    stRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      const list = data.data?.list || []
      const adjusted = list.filter(x => x.status === 'ADJUSTED').length
      stDone.value = `共 ${data.data?.total || 0} 份多方对账单，当前页 ${list.length} 份${adjusted ? `，含 ${adjusted} 份退款冲销调整单（ADJUSTED）` : ''}`
    } else {
      stError.value = tipErrorMessage(data)
    }
  } catch (e) {
    stError.value = tipErrorMessage(e?.response?.data) || e.message
  } finally {
    stLoading.value = false
  }
}

const EX_SCENARIOS = {
  csv: { role: 'HQ', period: '2026-12', partyId: '', format: 'CSV', key: '' },
  excel: { role: 'HQ', period: '2026-12', partyId: '', format: 'EXCEL', key: '' },
  party: { role: 'HQ', period: '2026-12', partyId: 'WH-1001', format: 'CSV', key: '' },
  idem: { role: 'HQ', period: '2026-12', partyId: '', format: 'CSV', key: 'export-idem-demo-001' },
  noToken: { role: '', period: '2026-12', partyId: '', format: 'CSV', key: '' },
  consumer: { role: 'CONSUMER', period: '2026-12', partyId: '', format: 'CSV', key: '' },
  badFormat: { role: 'HQ', period: '2026-12', partyId: '', format: 'PDF', key: '' },
  badPeriod: { role: 'HQ', period: '2026-13', partyId: '', format: 'CSV', key: '' },
  missing: { role: 'HQ', period: '', partyId: '', format: 'CSV', key: '' }
}

async function getExportToken() {
  return exRole.value
    ? (await getMockToken(exRole.value, exRole.value === 'HQ' ? 'HQ-0001' : 'U202612220001')).data?.data?.token
    : ''
}

async function pollExportTask(token, taskId) {
  for (let i = 0; i < 25; i++) {
    await new Promise(resolve => setTimeout(resolve, 200))
    const { data } = await getExportTask(token, taskId)
    if (data.code !== 0) {
      exError.value = tipErrorMessage(data)
      return
    }
    const task = data.data
    exTaskDetail.value = task
    exRaw.value = JSON.stringify(data, null, 2)
    if (task.status !== 'PROCESSING') {
      exDone.value = task.status === 'SUCCESS'
        ? `任务 ${task.taskId} 已完成，共 ${task.rowCount} 条对账单；站内通知：${task.notifyContent || ''}`
        : `任务 ${task.taskId} 失败：${task.failReason || '未知原因'}`
      if (task.status === 'FAILED') exError.value = `导出失败：${task.failReason || '未知原因'}`
      return
    }
  }
  exDone.value = `任务 ${task.taskId} 仍在处理中，可点击「查询任务」继续轮询`
}

async function handleStatementExport(scenario = null) {
  if (scenario) {
    const s = EX_SCENARIOS[scenario]
    exRole.value = s.role
    exPeriod.value = s.period
    exPartyId.value = s.partyId
    exFormat.value = s.format
    exKey.value = s.key
  }
  exLoading.value = true
  exError.value = ''
  exDone.value = ''
  exRaw.value = ''
  exTaskDetail.value = null
  try {
    const token = await getExportToken()
    const body = { format: exFormat.value }
    if (exPeriod.value.trim()) body.period = exPeriod.value.trim()
    if (exPartyId.value.trim()) body.partyId = exPartyId.value.trim()
    const { data } = await exportStatements(token, body, exKey.value.trim())
    exRaw.value = JSON.stringify(data, null, 2)
    if (data.code !== 0) {
      exError.value = tipErrorMessage(data)
      return
    }
    exTaskId.value = data.data?.taskId || ''
    exDone.value = `已提交异步任务 ${exTaskId.value}，状态 ${data.data?.status}（完成后通过站内消息通知下载链接）`
    await pollExportTask(token, exTaskId.value)
  } catch (e) {
    exError.value = tipErrorMessage(e?.response?.data) || e.message
  } finally {
    exLoading.value = false
  }
}

async function handleExportTaskQuery(taskId = exTaskId.value) {
  if (!taskId.trim()) {
    exError.value = '请先填写 taskId'
    return
  }
  exLoading.value = true
  exError.value = ''
  exDone.value = ''
  try {
    const token = await getExportToken()
    const { data } = await getExportTask(token, taskId.trim())
    exRaw.value = JSON.stringify(data, null, 2)
    if (data.code !== 0) {
      exError.value = tipErrorMessage(data)
      return
    }
    exTaskDetail.value = data.data
    exDone.value = `任务 ${data.data.taskId} · ${data.data.status} · ${data.data.fileName || '文件生成中'}`
    if (data.data.status === 'PROCESSING' && exRole.value === 'HQ') {
      await pollExportTask(token, data.data.taskId)
    }
  } catch (e) {
    exError.value = tipErrorMessage(e?.response?.data) || e.message
  } finally {
    exLoading.value = false
  }
}

async function handleExportDownload() {
  if (!exTaskId.value.trim()) return
  exDownloading.value = true
  exError.value = ''
  try {
    const token = await getExportToken()
    const res = await downloadExportTask(token, exTaskId.value.trim())
    const blob = new Blob([res.data])
    const fileName = exTaskDetail.value?.fileName || `statement-${exTaskId.value}.bin`
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = fileName
    document.body.appendChild(link)
    link.click()
    link.remove()
    URL.revokeObjectURL(url)
    exDone.value = `已下载 ${fileName}（${blob.size} 字节）`
  } catch (e) {
    exError.value = e?.response?.data instanceof Blob
      ? `下载失败（${e.response.status}）`
      : (tipErrorMessage(e?.response?.data) || e.message)
  } finally {
    exDownloading.value = false
  }
}

const PS_SCENARIOS = {
  execNormal: { action: 'execute', role: 'HQ', orderNo: 'O202612220000904', key: '', skipDelay: true, fail: '' },
  execDue: { action: 'execute', role: 'HQ', orderNo: 'O202612220000904', key: '', skipDelay: false, fail: '' },
  execIdem: { action: 'execute', role: 'HQ', orderNo: 'O202612220000904', key: 'v2-ps-idem-904-001', skipDelay: true, fail: '' },
  execFail: { action: 'execute', role: 'HQ', orderNo: 'O202612220000904', key: '', skipDelay: true, fail: 'PROFIT_SHARE' },
  execNoKey: { action: 'execute', role: 'HQ', orderNo: 'O202612220000904', key: '', skipDelay: true, fail: '', omitKey: true },
  execNoToken: { action: 'execute', role: '', orderNo: 'O202612220000904', key: '', skipDelay: true, fail: '' },
  execConsumer: { action: 'execute', role: 'CONSUMER', orderNo: 'O202612220000904', key: '', skipDelay: true, fail: '' },
  rbNormal: { action: 'rollback', role: 'HQ', orderNo: 'O202612220000905', refundNo: 'R202612220000905', fail: '' },
  rbFail: { action: 'rollback', role: 'HQ', orderNo: 'O202612220000905', refundNo: 'R202612220000905', fail: 'PROFIT_SHARE_ROLLBACK' },
  rbNotFound: { action: 'rollback', role: 'HQ', orderNo: 'O202612220000905', refundNo: 'R-NOT-EXIST', fail: '' },
  rbNoToken: { action: 'rollback', role: '', orderNo: 'O202612220000905', refundNo: 'R202612220000905', fail: '' },
  rbConsumer: { action: 'rollback', role: 'CONSUMER', orderNo: 'O202612220000905', refundNo: 'R202612220000905', fail: '' }
}

async function getPsToken() {
  return psRole.value
    ? (await getMockToken(psRole.value, psRole.value === 'HQ' ? 'HQ-0001' : 'U202612220001')).data?.data?.token
    : ''
}

async function handleProfitShare(scenario = null) {
  const s = scenario ? PS_SCENARIOS[scenario] : { action: 'execute' }
  if (scenario) {
    psRole.value = s.role
    psOrderNo.value = s.orderNo
    psKey.value = s.key || ''
    psSkipDelay.value = !!s.skipDelay
    psFailProvider.value = s.fail || ''
    if (s.refundNo) psRefundNo.value = s.refundNo
  }
  psLoading.value = true
  psError.value = ''
  psDone.value = ''
  psRaw.value = ''
  try {
    const token = await getPsToken()
    const isExec = s.action === 'execute'
    const key = isExec ? (s.omitKey ? '' : (psKey.value.trim() || crypto.randomUUID())) : ''
    if (isExec) psKey.value = key
    const { data } = isExec
      ? await executeProfitShare(token, psOrderNo.value.trim(), key, psSkipDelay.value, psFailProvider.value.trim())
      : await rollbackProfitShare(token, psOrderNo.value.trim(), psRefundNo.value.trim(), psFailProvider.value.trim())
    psRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      psDone.value = isExec
        ? `V2 分账成功：${data.data?.shareNo} · ${data.data?.status} · 二级商户 ${data.data?.receivers?.length || 0} 笔`
        : 'V2 分账回退成功（固定 success 响应）'
    } else {
      psError.value = tipErrorMessage(data)
    }
  } catch (e) {
    const status = e?.response?.status
    const body = e?.response?.data
    psRaw.value = JSON.stringify(body || { error: e.message }, null, 2)
    psError.value = (status ? `HTTP ${status} · ` : '') + (tipErrorMessage(body) || e.message)
  } finally {
    psLoading.value = false
  }
}

function parseReceiversText(text) {
  if (!text || !text.trim()) return []
  return text.split(',').map(item => {
    const [partyType, merchantId, amount] = item.trim().split(':')
    return partyType && merchantId && amount ? { partyType, merchantId, amount } : null
  }).filter(Boolean)
}

function receiversToText(list) {
  return (list || []).map(r => `${r.partyType}:${r.merchantId}:${r.amount}`).join(',')
}

async function loadPscbState() {
  try {
    const { data } = await getProfitShareCallbackState()
    pscbState.value = data.data || null
    pscbRaw.value = JSON.stringify(data, null, 2)
  } catch (e) {
    pscbError.value = tipErrorMessage(e?.response?.data) || e.message
  }
}

async function handleProfitShareCallback(scenario = null) {
  pscbLoading.value = true
  pscbError.value = ''
  pscbDone.value = ''
  pscbRaw.value = ''
  try {
    const st = (await getProfitShareCallbackState()).data?.data || {}
    pscbState.value = st
    const lastExec = st.executions?.[0]
    const lastRb = st.rollbacks?.[0]
    let shareNo = pscbShareNo.value.trim()
    let orderNo = pscbOrderNo.value.trim()
    let result = pscbResult.value
    let receiversText = pscbReceivers.value.trim()

    if (scenario === 'rollbackSuccess' || scenario === 'rollbackFail') {
      shareNo = lastRb?.rollback_no || 'RB-NOT-EXIST'
      orderNo = lastRb?.order_no || orderNo || lastExec?.order_no || ''
      result = scenario === 'rollbackFail' ? 'FAIL' : 'SUCCESS'
      receiversText = receiversToText([{
        partyType: lastRb?.party_type || 'WAREHOUSE',
        merchantId: 'MCH-TEST',
        amount: lastRb?.amount || '0.00'
      }])
    } else if (!shareNo && !orderNo && lastExec) {
      shareNo = lastExec.share_no
      orderNo = lastExec.order_no
      if (!receiversText && lastExec.receivers_json) {
        try { receiversText = receiversToText(JSON.parse(lastExec.receivers_json)) } catch (_) { /* ignore */ }
      }
    }
    if (scenario === 'success' || scenario === 'fail') result = scenario === 'fail' ? 'FAIL' : 'SUCCESS'
    if (scenario === 'amountMismatch') {
      result = 'SUCCESS'
      receiversText = receiversText
        ? receiversText.replace(/(\d+\.\d{2})$/, '99.99')
        : 'WAREHOUSE:MCH-WH-1001:99.99'
    }
    if (scenario === 'missing') {
      shareNo = 'PS-NOT-EXIST'
      orderNo = 'O-NOT-EXIST'
      result = 'SUCCESS'
      receiversText = ''
    }
    pscbShareNo.value = shareNo
    pscbOrderNo.value = orderNo
    pscbResult.value = result
    pscbReceivers.value = receiversText

    const receivers = parseReceiversText(receiversText)
    const body = { shareNo, orderNo, result, receivers }
    const signParams = { shareNo, orderNo, result, receivers: receiversText }
    if (scenario === 'expired') signParams.timestamp = String(Math.floor(Date.now() / 1000) - 600)
    const signed = (await getProfitShareCallbackSign(signParams)).data?.data || {}
    const sign = scenario === 'badSign' ? 'deadbeef'.repeat(8) : signed.sign
    const { data } = await sendProfitShareCallback(body, sign, signed.timestamp)
    pscbRaw.value = JSON.stringify({ sign, timestamp: signed.timestamp, response: data }, null, 2)
    if (data.code === 0) {
      pscbDone.value = `回调已接收（固定 success）· 结果 ${result} · 请查看下方回调日志与人工队列`
      await loadPscbState()
    } else {
      pscbError.value = tipErrorMessage(data)
    }
  } catch (e) {
    pscbRaw.value = JSON.stringify(e?.response?.data || { error: e.message }, null, 2)
    pscbError.value = (e?.response?.status ? `HTTP ${e.response.status} · ` : '') + (tipErrorMessage(e?.response?.data) || e.message)
  } finally {
    pscbLoading.value = false
  }
}

async function handleAdminWarehouses(scenario = null) {
  awLoading.value = true
  awError.value = ''
  awResult.value = null
  awRaw.value = ''
  try {
    let role = awRole.value
    let status = awStatus.value.trim()
    let district = awDistrict.value.trim()
    let page = Number(awPage.value) || 1
    let pageSize = Number(awPageSize.value) || 20
    if (scenario === 'all') { role = 'HQ'; status = ''; district = ''; page = 1 }
    if (scenario === 'online') { role = 'HQ'; status = 'ONLINE'; district = ''; page = 1 }
    if (scenario === 'busy') { role = 'HQ'; status = 'BUSY'; district = ''; page = 1 }
    if (scenario === 'district') { role = 'HQ'; status = ''; district = '南山'; page = 1 }
    if (scenario === 'invalidStatus') { role = 'HQ'; status = 'UNKNOWN'; district = ''; page = 1 }
    if (scenario === 'forbidden') { role = 'CONSUMER'; status = ''; district = ''; page = 1 }
    awRole.value = role
    awStatus.value = status
    awDistrict.value = district
    awPage.value = page
    awPageSize.value = pageSize
    const token = (await getMockToken(role)).data?.data?.token
    const { data } = await getAdminWarehouses(token, { status, district, page, pageSize })
    awRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      awResult.value = data.data
    } else {
      awError.value = tipErrorMessage(data)
    }
  } catch (e) {
    awRaw.value = JSON.stringify(e?.response?.data || { error: e.message }, null, 2)
    awError.value = (e?.response?.status ? `HTTP ${e.response.status} · ` : '') + (tipErrorMessage(e?.response?.data) || e.message)
  } finally {
    awLoading.value = false
  }
}

async function handleAdminWarehouseCreate(scenario = null) {
  awCreateLoading.value = true
  awCreateError.value = ''
  awCreateDone.value = ''
  awCreateRaw.value = ''
  try {
    let role = 'HQ'
    let name = awCreateName.value.trim() || `测试前置仓-${Date.now().toString().slice(-6)}`
    let ownerId = awCreateOwner.value.trim()
    let lng = Number(awCreateLng.value)
    let lat = Number(awCreateLat.value)
    let businessHours = awCreateHours.value.trim()
    let radius = Number(awCreateRadius.value) || 3000
    let key = awCreateKey.value.trim()
    if (scenario === 'dupName') { name = '南山科技园前置仓'; key = '' }
    if (scenario === 'badHours') { businessHours = '22:00-09:00'; key = '' }
    if (scenario === 'badCoord') { lng = 999; key = '' }
    if (scenario === 'forbidden') { role = 'CONSUMER'; key = '' }
    if (scenario === 'idempotent') { key = 'aw-create-fixed-001' }
    awCreateName.value = name
    awCreateOwner.value = ownerId
    awCreateLng.value = String(lng)
    awCreateLat.value = String(lat)
    awCreateHours.value = businessHours
    awCreateRadius.value = radius
    awCreateKey.value = key
    const token = (await getMockToken(role)).data?.data?.token
    const { data } = await createAdminWarehouse(token, {
      name, ownerId, lng, lat, businessHours, radius,
      phone: awCreatePhone.value.trim(), address: awCreateAddress.value.trim()
    }, key)
    awCreateRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      awCreateDone.value = `仓库已创建：#${data.data.id} ${data.data.name} · 状态 ${data.data.status}（待入驻审核）`
      await handleAdminWarehouses()
    } else {
      awCreateError.value = tipErrorMessage(data)
    }
  } catch (e) {
    awCreateRaw.value = JSON.stringify(e?.response?.data || { error: e.message }, null, 2)
    awCreateError.value = (e?.response?.status ? `HTTP ${e.response.status} · ` : '') + (tipErrorMessage(e?.response?.data) || e.message)
  } finally {
    awCreateLoading.value = false
  }
}

async function handleAdminWarehouseAudit(scenario = null) {
  awAuditLoading.value = true
  awAuditError.value = ''
  awAuditDone.value = ''
  awAuditRaw.value = ''
  try {
    let role = 'HQ'
    let id = awAuditId.value.trim()
    let auditResult = awAuditResult.value
    let remark = awAuditRemark.value.trim()
    if (scenario === 'createThenPass') {
      const hqToken = (await getMockToken('HQ')).data?.data?.token
      const created = await createAdminWarehouse(hqToken, {
        name: `入驻审核演示仓-${Date.now().toString().slice(-6)}`,
        ownerId: 'W-020', lng: 113.92, lat: 22.56
      })
      if (created.data.code !== 0) throw new Error(tipErrorMessage(created.data))
      id = created.data.data.id
      auditResult = 'PASS'
      remark = '资质齐全，同意入驻'
    }
    if (scenario === 'pass') auditResult = 'PASS'
    if (scenario === 'reject') auditResult = 'REJECT'
    if (scenario === 'alreadyAudited') { id = '1001'; auditResult = 'PASS' }
    if (scenario === 'invalidResult') auditResult = 'UNKNOWN'
    if (scenario === 'notFound') id = '999999'
    if (scenario === 'forbidden') { role = 'CONSUMER'; id = '1004'; auditResult = 'PASS' }
    awAuditId.value = id
    awAuditResult.value = auditResult
    awAuditRemark.value = remark
    const token = (await getMockToken(role)).data?.data?.token
    const { data } = await auditAdminWarehouse(token, id, { auditResult, remark })
    awAuditRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      awAuditDone.value = `审核完成：#${data.data.id} ${data.data.name} · ${data.data.auditResult} → 状态 ${data.data.status}`
      await handleAdminWarehouses()
    } else {
      awAuditError.value = tipErrorMessage(data)
    }
  } catch (e) {
    awAuditRaw.value = JSON.stringify(e?.response?.data || { error: e.message }, null, 2)
    awAuditError.value = (e?.response?.status ? `HTTP ${e.response.status} · ` : '') + (tipErrorMessage(e?.response?.data) || e.message)
  } finally {
    awAuditLoading.value = false
  }
}

async function handleAdminWarehouseStatus(scenario = null) {
  awStatusLoading.value = true
  awStatusError.value = ''
  awStatusDone.value = ''
  awStatusRaw.value = ''
  try {
    let role = awStatusRole.value
    let userId = awStatusUserId.value.trim()
    let id = awStatusId.value.trim()
    let status = awStatusValue.value
    if (scenario === 'fullFlow') {
      const hqToken = (await getMockToken('HQ')).data?.data?.token
      const created = await createAdminWarehouse(hqToken, {
        name: `营业状态演示仓-${Date.now().toString().slice(-6)}`,
        ownerId: 'W-001', lng: 113.96, lat: 22.55
      })
      if (created.data.code !== 0) throw new Error(tipErrorMessage(created.data))
      id = created.data.data.id
      await auditAdminWarehouse(hqToken, id, { auditResult: 'PASS', remark: '同意入驻' })
      role = 'HQ'
      status = 'ONLINE'
    }
    if (scenario === 'online') { role = 'HQ'; status = 'ONLINE' }
    if (scenario === 'busy') { role = 'HQ'; status = 'BUSY' }
    if (scenario === 'offline') { role = 'HQ'; status = 'OFFLINE' }
    if (scenario === 'unaudited') { role = 'HQ'; id = '1004'; status = 'ONLINE' }
    if (scenario === 'invalidStatus') { role = 'HQ'; status = 'CLOSED' }
    if (scenario === 'notFound') { role = 'HQ'; id = '999999'; status = 'ONLINE' }
    if (scenario === 'ownerAllowed') { role = 'WAREHOUSE'; userId = 'W-001'; id = '1001'; status = 'BUSY' }
    if (scenario === 'ownerDenied') { role = 'WAREHOUSE'; userId = 'W-002'; id = '1001'; status = 'BUSY' }
    if (scenario === 'forbidden') { role = 'CONSUMER'; userId = 'U202612220001'; id = '1001'; status = 'ONLINE' }
    awStatusId.value = id
    awStatusValue.value = status
    awStatusRole.value = role
    awStatusUserId.value = userId
    const token = (await getMockToken(role, userId)).data?.data?.token
    const { data } = await updateAdminWarehouseStatus(token, id, status)
    awStatusRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      awStatusDone.value = `状态已更新：#${data.data.id} ${data.data.name} → ${data.data.status}`
      await handleAdminWarehouses()
    } else {
      awStatusError.value = tipErrorMessage(data)
    }
  } catch (e) {
    awStatusRaw.value = JSON.stringify(e?.response?.data || { error: e.message }, null, 2)
    awStatusError.value = (e?.response?.status ? `HTTP ${e.response.status} · ` : '') + (tipErrorMessage(e?.response?.data) || e.message)
  } finally {
    awStatusLoading.value = false
  }
}

async function handleAdminProducts(scenario = null) {
  apLoading.value = true
  apError.value = ''
  apResult.value = null
  apRaw.value = ''
  try {
    let role = apRole.value
    let spuId = apSpuId.value.trim()
    let shelfCode = apShelfCode.value.trim()
    let status = apStatus.value
    let page = Number(apPage.value) || 1
    let pageSize = Number(apPageSize.value) || 20
    if (scenario === 'all') { role = 'HQ'; spuId = ''; shelfCode = ''; status = ''; page = 1 }
    if (scenario === 'spu') { role = 'HQ'; spuId = 'SPU-1001'; shelfCode = ''; status = ''; page = 1 }
    if (scenario === 'shelf') { role = 'HQ'; spuId = ''; shelfCode = 'A-01'; status = ''; page = 1 }
    if (scenario === 'shelfPrefix') { role = 'HQ'; spuId = ''; shelfCode = 'A'; status = ''; page = 1 }
    if (scenario === 'onSale') { role = 'HQ'; spuId = ''; shelfCode = ''; status = 'ON_SALE'; page = 1 }
    if (scenario === 'paging') { role = 'HQ'; spuId = ''; shelfCode = ''; status = ''; page = 2; pageSize = 2 }
    if (scenario === 'invalidStatus') { role = 'HQ'; spuId = ''; shelfCode = ''; status = 'UNKNOWN'; page = 1 }
    if (scenario === 'forbidden') { role = 'CONSUMER'; spuId = ''; shelfCode = ''; status = ''; page = 1 }
    apRole.value = role
    apSpuId.value = spuId
    apShelfCode.value = shelfCode
    apStatus.value = status
    apPage.value = page
    apPageSize.value = pageSize
    const token = (await getMockToken(role)).data?.data?.token
    const { data } = await getAdminProducts(token, { spuId, shelfCode, status, page, pageSize })
    apRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) apResult.value = data.data
    else apError.value = tipErrorMessage(data)
  } catch (e) {
    apRaw.value = JSON.stringify(e?.response?.data || { error: e.message }, null, 2)
    apError.value = (e?.response?.status ? `HTTP ${e.response.status} · ` : '') + (tipErrorMessage(e?.response?.data) || e.message)
  } finally {
    apLoading.value = false
  }
}

async function handleAdminProductCreate(scenario = null) {
  const num = (v) => {
    if (v === '' || v === null || v === undefined) return null
    const n = Number(v)
    return Number.isFinite(n) ? n : v
  }
  let role = apcRole.value
  let title = apcTitle.value.trim()
  let price = apcPrice.value
  let shelfCode = apcShelfCode.value.trim()
  let images = apcImages.value.split(',').map(s => s.trim()).filter(Boolean)
  let subtitle = apcSubtitle.value.trim()
  let originalPrice = apcOriginalPrice.value
  let categoryId = apcCategoryId.value.trim()
  let supportGreetingCard = apcSupportCard.value
  let bundleItems = apcBundleItems.value.trim()
  let idempotencyKey = apcIdempotencyKey.value.trim()

  if (scenario === 'minimal') {
    role = 'HQ'; title = '新建时令鲜果礼盒'; price = '39.90'; shelfCode = 'E-01'
    images = []; subtitle = ''; originalPrice = ''; categoryId = ''; supportGreetingCard = false
    bundleItems = ''; idempotencyKey = ''
  }
  if (scenario === 'bundle') {
    role = 'HQ'; title = '周末下午茶双人套装'; price = '99.00'; shelfCode = 'E-02'
    images = ['https://cdn.example.com/p/tea-1.jpg', 'https://cdn.example.com/p/tea-2.jpg']
    subtitle = '蛋糕 + 咖啡 + 鲜花'; originalPrice = '128.00'; categoryId = 'CAT-BUNDLE'
    supportGreetingCard = true
    bundleItems = '[{"name":"草莓慕斯蛋糕","qty":1,"imageUrl":"https://cdn.example.com/p/cake.jpg"},{"name":"精品咖啡","qty":2}]'
    idempotencyKey = ''
  }
  if (scenario === 'idempotent') {
    role = 'HQ'; title = '幂等键测试商品'; price = '19.90'; shelfCode = 'E-03'
    images = []; subtitle = ''; originalPrice = ''; categoryId = ''; supportGreetingCard = false
    bundleItems = ''; idempotencyKey = 'apc-create-e2e-001'
  }
  if (scenario === 'duplicateShelf') {
    role = 'HQ'; title = '货架冲突商品'; price = '19.90'; shelfCode = 'A-01'
    images = []; subtitle = ''; originalPrice = ''; categoryId = ''; supportGreetingCard = false
    bundleItems = ''; idempotencyKey = ''
  }
  if (scenario === 'badShelf') {
    role = 'HQ'; title = '货架码非法商品'; price = '19.90'; shelfCode = 'X-999'
    images = []; subtitle = ''; originalPrice = ''; categoryId = ''; supportGreetingCard = false
    bundleItems = ''; idempotencyKey = ''
  }
  if (scenario === 'badPrice') {
    role = 'HQ'; title = '价格非法商品'; price = '0'; shelfCode = 'E-04'
    images = []; subtitle = ''; originalPrice = ''; categoryId = ''; supportGreetingCard = false
    bundleItems = ''; idempotencyKey = ''
  }
  if (scenario === 'badBundle') {
    role = 'HQ'; title = '套装内容物非法商品'; price = '29.90'; shelfCode = 'E-05'
    images = []; subtitle = ''; originalPrice = ''; categoryId = ''; supportGreetingCard = false
    bundleItems = '[{"name":"缺数量商品"}]'; idempotencyKey = ''
  }
  if (scenario === 'forbidden') {
    role = 'WAREHOUSE'; title = '无权新建商品'; price = '19.90'; shelfCode = 'E-06'
    images = []; subtitle = ''; originalPrice = ''; categoryId = ''; supportGreetingCard = false
    bundleItems = ''; idempotencyKey = ''
  }

  apcRole.value = role
  apcTitle.value = title
  apcPrice.value = price
  apcShelfCode.value = shelfCode
  apcImages.value = images.join(', ')
  apcSubtitle.value = subtitle
  apcOriginalPrice.value = originalPrice
  apcCategoryId.value = categoryId
  apcSupportCard.value = supportGreetingCard
  apcBundleItems.value = bundleItems
  apcIdempotencyKey.value = idempotencyKey

  apcLoading.value = true
  apcError.value = ''
  apcDone.value = ''
  apcRaw.value = ''
  try {
    const payload = { title, price: num(price), shelfCode }
    if (subtitle) payload.subtitle = subtitle
    if (images.length) payload.images = images
    if (originalPrice !== '') payload.originalPrice = num(originalPrice)
    if (categoryId) payload.categoryId = categoryId
    if (supportGreetingCard) payload.supportGreetingCard = true
    if (bundleItems) payload.bundleItems = JSON.parse(bundleItems)
    const token = (await getMockToken(role)).data?.data?.token
    const { data } = await createAdminProduct(token, payload, idempotencyKey)
    apcRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      apcDone.value = `已创建 ${data.data.spuId} · 货架 ${data.data.shelfCode} · SKU ${data.data.skuIds?.join('、')}`
    } else {
      apcError.value = tipErrorMessage(data)
    }
  } catch (e) {
    apcRaw.value = JSON.stringify(e?.response?.data || { error: e.message }, null, 2)
    apcError.value = (e?.response?.status ? `HTTP ${e.response.status} · ` : '') + (tipErrorMessage(e?.response?.data) || e.message)
  } finally {
    apcLoading.value = false
  }
}

async function handleAdminProductUpdate(scenario = null) {
  const num = (v) => {
    if (v === '' || v === null || v === undefined) return null
    const n = Number(v)
    return Number.isFinite(n) ? n : v
  }
  let role = apuRole.value
  let id = apuId.value.trim()
  let title = apuTitle.value.trim()
  let price = apuPrice.value
  let shelfCode = apuShelfCode.value.trim()
  let images = apuImages.value.trim()
  let status = apuStatus.value
  let bundleItems = apuBundleItems.value.trim()
  let supportCard = apuSupportCard.value

  if (scenario === 'price') {
    role = 'HQ'; id = '3001'; title = ''; price = '39.90'; shelfCode = ''; images = ''; status = ''; bundleItems = ''; supportCard = ''
  }
  if (scenario === 'offSale') {
    role = 'HQ'; id = '3001'; title = ''; price = ''; shelfCode = ''; images = ''; status = 'OFF_SALE'; bundleItems = ''; supportCard = ''
  }
  if (scenario === 'onSale') {
    role = 'HQ'; id = '3001'; title = ''; price = ''; shelfCode = ''; images = ''; status = 'ON_SALE'; bundleItems = ''; supportCard = ''
  }
  if (scenario === 'title') {
    role = 'HQ'; id = '3001'; title = '夏日清凉水果礼盒（编辑版）'; price = ''; shelfCode = ''; images = ''; status = ''; bundleItems = ''; supportCard = ''
  }
  if (scenario === 'bundleClear') {
    role = 'HQ'; id = 'SPU-1001'; title = ''; price = ''; shelfCode = ''; images = ''; status = ''; bundleItems = '[]'; supportCard = ''
  }
  if (scenario === 'spuId') {
    role = 'HQ'; id = 'SPU-1002'; title = ''; price = '72.00'; shelfCode = ''; images = ''; status = ''; bundleItems = ''; supportCard = ''
  }
  if (scenario === 'duplicateShelf') {
    role = 'HQ'; id = '3001'; title = ''; price = ''; shelfCode = 'B-01'; images = ''; status = ''; bundleItems = ''; supportCard = ''
  }
  if (scenario === 'badStatus') {
    role = 'HQ'; id = '3001'; title = ''; price = ''; shelfCode = ''; images = ''; status = 'UNKNOWN'; bundleItems = ''; supportCard = ''
  }
  if (scenario === 'notFound') {
    role = 'HQ'; id = '999999'; title = ''; price = '9.90'; shelfCode = ''; images = ''; status = ''; bundleItems = ''; supportCard = ''
  }
  if (scenario === 'empty') {
    role = 'HQ'; id = '3001'; title = ''; price = ''; shelfCode = ''; images = ''; status = ''; bundleItems = ''; supportCard = ''
  }
  if (scenario === 'forbidden') {
    role = 'WAREHOUSE'; id = '3001'; title = ''; price = '19.90'; shelfCode = ''; images = ''; status = ''; bundleItems = ''; supportCard = ''
  }

  apuRole.value = role
  apuId.value = id
  apuTitle.value = title
  apuPrice.value = price
  apuShelfCode.value = shelfCode
  apuImages.value = images
  apuStatus.value = status
  apuBundleItems.value = bundleItems
  apuSupportCard.value = supportCard

  apuLoading.value = true
  apuError.value = ''
  apuDone.value = ''
  apuRaw.value = ''
  try {
    const payload = {}
    if (title) payload.title = title
    if (price !== '') payload.price = num(price)
    if (shelfCode) payload.shelfCode = shelfCode
    if (images) payload.images = images.split(',').map(s => s.trim()).filter(Boolean)
    if (status) payload.status = status
    if (bundleItems) payload.bundleItems = JSON.parse(bundleItems)
    if (supportCard !== '') payload.supportGreetingCard = supportCard === 'true'
    const token = (await getMockToken(role)).data?.data?.token
    const { data } = await updateAdminProduct(token, id, payload)
    apuRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      apuDone.value = `已更新 ${data.data.spuId} · ¥${data.data.price} · ${data.data.status}`
    } else {
      apuError.value = tipErrorMessage(data)
    }
  } catch (e) {
    apuRaw.value = JSON.stringify(e?.response?.data || { error: e.message }, null, 2)
    apuError.value = (e?.response?.status ? `HTTP ${e.response.status} · ` : '') + (tipErrorMessage(e?.response?.data) || e.message)
  } finally {
    apuLoading.value = false
  }
}

async function handleAdminOrders(scenario = null) {
  let role = aoRole.value
  let status = aoStatus.value
  let warehouseId = aoWarehouseId.value.trim()
  let startTime = aoStartTime.value.trim()
  let endTime = aoEndTime.value.trim()
  let exceptionOnly = aoExceptionOnly.value
  let page = aoPage.value
  let pageSize = aoPageSize.value

  if (scenario === 'all') {
    role = 'HQ'; status = ''; warehouseId = ''; startTime = ''; endTime = ''; exceptionOnly = false; page = 1; pageSize = 20
  }
  if (scenario === 'waitAccept') {
    role = 'HQ'; status = 'WAIT_ACCEPT'; warehouseId = ''; startTime = ''; endTime = ''; exceptionOnly = false; page = 1; pageSize = 20
  }
  if (scenario === 'exception') {
    role = 'HQ'; status = ''; warehouseId = ''; startTime = ''; endTime = ''; exceptionOnly = true; page = 1; pageSize = 20
  }
  if (scenario === 'warehouse') {
    role = 'HQ'; status = ''; warehouseId = '1001'; startTime = ''; endTime = ''; exceptionOnly = false; page = 1; pageSize = 20
  }
  if (scenario === 'timeRange') {
    role = 'HQ'; status = ''; warehouseId = ''; startTime = '2026-12-22 10:10:00'; endTime = '2026-12-22 10:30:00'; exceptionOnly = false; page = 1; pageSize = 20
  }
  if (scenario === 'page') {
    role = 'HQ'; status = ''; warehouseId = ''; startTime = ''; endTime = ''; exceptionOnly = false; page = 2; pageSize = 2
  }
  if (scenario === 'warehouseRole') {
    role = 'WAREHOUSE'; status = ''; warehouseId = ''; startTime = ''; endTime = ''; exceptionOnly = false; page = 1; pageSize = 20
  }
  if (scenario === 'forbidden') {
    role = 'CONSUMER'; status = ''; warehouseId = ''; startTime = ''; endTime = ''; exceptionOnly = false; page = 1; pageSize = 20
  }
  if (scenario === 'noToken') {
    role = 'NONE'; status = ''; warehouseId = ''; startTime = ''; endTime = ''; exceptionOnly = false; page = 1; pageSize = 20
  }
  if (scenario === 'badStatus') {
    role = 'HQ'; status = 'UNKNOWN'; warehouseId = ''; startTime = ''; endTime = ''; exceptionOnly = false; page = 1; pageSize = 20
  }
  if (scenario === 'badTime') {
    role = 'HQ'; status = ''; warehouseId = ''; startTime = '2026-12-23'; endTime = '2026-12-22'; exceptionOnly = false; page = 1; pageSize = 20
  }
  if (scenario === 'badWarehouse') {
    role = 'HQ'; status = ''; warehouseId = 'abc'; startTime = ''; endTime = ''; exceptionOnly = false; page = 1; pageSize = 20
  }

  aoRole.value = role
  aoStatus.value = status
  aoWarehouseId.value = warehouseId
  aoStartTime.value = startTime
  aoEndTime.value = endTime
  aoExceptionOnly.value = exceptionOnly
  aoPage.value = page
  aoPageSize.value = pageSize

  aoLoading.value = true
  aoError.value = ''
  aoResult.value = null
  aoRaw.value = ''
  try {
    const params = { page, pageSize }
    if (status) params.status = status
    if (warehouseId) params.warehouseId = warehouseId
    if (startTime) params.startTime = startTime
    if (endTime) params.endTime = endTime
    if (exceptionOnly) params.exceptionOnly = true
    const token = role === 'NONE' ? '' : (await getMockToken(role, role === 'WAREHOUSE' ? 'W-001' : undefined)).data?.data?.token
    const { data } = await getAdminOrders(token, params)
    aoRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      aoResult.value = data.data
    } else {
      aoError.value = tipErrorMessage(data)
    }
  } catch (e) {
    aoRaw.value = JSON.stringify(e?.response?.data || { error: e.message }, null, 2)
    aoError.value = (e?.response?.status ? `HTTP ${e.response.status} · ` : '') + (tipErrorMessage(e?.response?.data) || e.message)
  } finally {
    aoLoading.value = false
  }
}

async function handleAdminOrderIntervene(scenario = null) {
  let role = aiRole.value
  let orderNo = aiOrderNo.value.trim()
  let action = aiAction.value
  let reason = aiReason.value.trim()
  let key = aiKey.value.trim()

  if (scenario === 'reschedule') {
    role = 'HQ'; orderNo = 'O202612220000904'; action = 'RESCHEDULE'; reason = '骑手长时间未接单，后台改派运力'; key = ''
  }
  if (scenario === 'refund') {
    role = 'HQ'; orderNo = 'O202612220000904'; action = 'REFUND'; reason = '客户投诉，后台全额退款'; key = ''
  }
  if (scenario === 'forceCancel') {
    role = 'HQ'; orderNo = 'O202612220000901'; action = 'FORCE_CANCEL'; reason = '仓库缺货，后台强制取消'; key = ''
  }
  if (scenario === 'warehouseRole') {
    role = 'WAREHOUSE'; orderNo = 'O202612220000902'; action = 'FORCE_CANCEL'; reason = 'W-001 所属仓强制取消'; key = ''
  }
  if (scenario === 'warehouseForbidden') {
    role = 'WAREHOUSE'; orderNo = 'O202612220000901'; action = 'FORCE_CANCEL'; reason = 'W-002 越权操作 1001 仓'; key = ''
  }
  if (scenario === 'consumer') {
    role = 'CONSUMER'; orderNo = 'O202612220000901'; action = 'FORCE_CANCEL'; reason = 'C 端越权'; key = ''
  }
  if (scenario === 'badAction') {
    role = 'HQ'; orderNo = 'O202612220000901'; action = 'DELETE'; reason = '非法动作'; key = ''
  }
  if (scenario === 'emptyReason') {
    role = 'HQ'; orderNo = 'O202612220000901'; action = 'FORCE_CANCEL'; reason = ''; key = ''
  }
  if (scenario === 'notFound') {
    role = 'HQ'; orderNo = 'O999999999'; action = 'FORCE_CANCEL'; reason = '订单不存在'; key = ''
  }
  if (scenario === 'stateConflict') {
    role = 'HQ'; orderNo = 'O202612220000904'; action = 'FORCE_CANCEL'; reason = '配送中禁止强制取消'; key = ''
  }
  if (scenario === 'idem') {
    role = 'HQ'; orderNo = 'O202612220000903'; action = 'REFUND'; reason = '幂等键重复验证'; key = 'intervene-idem-demo'
  }

  aiRole.value = role
  aiOrderNo.value = orderNo
  aiAction.value = action
  aiReason.value = reason
  aiKey.value = key

  aiLoading.value = true
  aiError.value = ''
  aiDone.value = ''
  aiRaw.value = ''
  try {
    const token = (await getMockToken(role, role === 'WAREHOUSE' ? (scenario === 'warehouseForbidden' ? 'W-002' : 'W-001') : undefined)).data?.data?.token
    const { data } = await interveneAdminOrder(token, orderNo, { action, reason }, key)
    aiRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      const d = data.data
      aiDone.value = `${d.action}：${d.beforeStatus} → ${d.afterStatus} · ${d.remark}`
    } else {
      aiError.value = tipErrorMessage(data)
    }
  } catch (e) {
    aiRaw.value = JSON.stringify(e?.response?.data || { error: e.message }, null, 2)
    aiError.value = (e?.response?.status ? `HTTP ${e.response.status} · ` : '') + (tipErrorMessage(e?.response?.data) || e.message)
  } finally {
    aiLoading.value = false
  }
}

async function handleAdminDashboard(scenario = null) {
  let role = adRole.value
  let days = adDays.value
  if (scenario === 'days7') { role = 'HQ'; days = 7 }
  if (scenario === 'days3') { role = 'HQ'; days = 3 }
  if (scenario === 'days1') { role = 'HQ'; days = 1 }
  if (scenario === 'badDays') { role = 'HQ'; days = 0 }
  if (scenario === 'forbidden') { role = 'WAREHOUSE'; days = 7 }
  if (scenario === 'noToken') { role = 'NONE'; days = 7 }
  adRole.value = role
  adDays.value = days
  adLoading.value = true
  adError.value = ''
  adResult.value = null
  adRaw.value = ''
  try {
    const token = role === 'NONE' ? '' : (await getMockToken(role)).data?.data?.token
    const { data } = await getAdminDashboardOverview(token, days)
    adRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) adResult.value = data.data
    else adError.value = tipErrorMessage(data)
  } catch (e) {
    adRaw.value = JSON.stringify(e?.response?.data || { error: e.message }, null, 2)
    adError.value = (e?.response?.status ? `HTTP ${e.response.status} · ` : '') + (tipErrorMessage(e?.response?.data) || e.message)
  } finally {
    adLoading.value = false
  }
}

async function handleFulfillmentReport(scenario = null) {
  let role = frRole.value
  if (scenario === 'hq' || scenario === 'voiceCall' || scenario === 'switchProvider') role = 'HQ'
  if (scenario === 'forbidden') role = 'WAREHOUSE'
  if (scenario === 'noToken') role = 'NONE'
  frRole.value = role
  frLoading.value = true
  frError.value = ''
  frDone.value = ''
  frResult.value = null
  frRaw.value = ''
  try {
    const token = role === 'NONE' ? '' : (await getMockToken(role)).data?.data?.token
    if (scenario === 'voiceCall' || scenario === 'switchProvider') {
      const hqToken = (await getMockToken('HQ')).data?.data?.token
      const isVoice = scenario === 'voiceCall'
      const deliveryNo = isVoice ? 'D202612220000902' : 'D202612220000904'
      const body = isVoice
        ? { action: 'VOICE_CALL', reason: 'WAREHOUSE_TIMEOUT' }
        : { action: 'SWITCH_PROVIDER', reason: 'RIDER_TIMEOUT' }
      const key = 'fr-' + scenario + '-' + Date.now() + '-' + Math.floor(Math.random() * 1000)
      const esc = await escalateDelivery(hqToken, deliveryNo, body, key)
      frRaw.value = '触发治理 · POST /v1/deliveries/' + deliveryNo + '/escalate\n'
        + JSON.stringify(esc.data, null, 2) + '\n\n'
      if (esc.data?.code !== 0) frDone.value = '治理动作未生效：' + tipErrorMessage(esc.data)
      else frDone.value = isVoice ? '已触发仓库接单超时语音外呼，报表外呼次数 +1' : '已触发骑手发单超时运力切换（PAOTUI-A → PAOTUI-B），报表切换次数 +1'
    }
    const { data } = await getAdminFulfillmentReport(token)
    frRaw.value += '履约报表 · GET /api/v1/admin/reports/fulfillment\n' + JSON.stringify(data, null, 2)
    if (data.code === 0) frResult.value = data.data
    else frError.value = tipErrorMessage(data)
  } catch (e) {
    frRaw.value += JSON.stringify(e?.response?.data || { error: e.message }, null, 2)
    frError.value = (e?.response?.status ? `HTTP ${e.response.status} · ` : '') + (tipErrorMessage(e?.response?.data) || e.message)
  } finally {
    frLoading.value = false
  }
}

async function handleAuditLogs(scenario = null) {
  let role = alRole.value
  let page = alPage.value
  let pageSize = alPageSize.value
  let orderNo = alOrderNo.value
  if (scenario === 'hq' || scenario === 'intervene') { role = 'HQ'; page = 1; pageSize = 20; orderNo = '' }
  if (scenario === 'page2') { role = 'HQ'; page = 2; pageSize = 5; orderNo = '' }
  if (scenario === 'orderNo') { role = 'HQ'; page = 1; pageSize = 20; orderNo = 'O202612220000903' }
  if (scenario === 'badPage') { role = 'HQ'; page = 0; pageSize = 20; orderNo = '' }
  if (scenario === 'warehouse') { role = 'WAREHOUSE'; page = 1; pageSize = 20; orderNo = '' }
  if (scenario === 'forbidden') { role = 'CONSUMER'; page = 1; pageSize = 20; orderNo = '' }
  if (scenario === 'noToken') { role = 'NONE'; page = 1; pageSize = 20; orderNo = '' }
  alRole.value = role
  alPage.value = page
  alPageSize.value = pageSize
  alOrderNo.value = orderNo
  alLoading.value = true
  alError.value = ''
  alDone.value = ''
  alResult.value = null
  alRaw.value = ''
  try {
    const token = role === 'NONE' ? '' : (await getMockToken(role)).data?.data?.token
    if (scenario === 'intervene') {
      const hqToken = (await getMockToken('HQ')).data?.data?.token
      const key = 'al-intervene-' + Date.now() + '-' + Math.floor(Math.random() * 1000)
      const iv = await interveneAdminOrder(hqToken, 'O202612220000901',
        { action: 'FORCE_CANCEL', reason: '操作审计日志联动验证' }, key)
      alRaw.value = '触发后台干预 · POST /v1/admin/orders/O202612220000901/intervene\n'
        + JSON.stringify(iv.data, null, 2) + '\n\n'
      alDone.value = iv.data?.code === 0
        ? '已执行 FORCE_CANCEL，t_op_log 新增后台操作审计记录'
        : '干预未生效：' + tipErrorMessage(iv.data)
    }
    const params = { page, pageSize }
    if (orderNo && orderNo.trim()) params.orderNo = orderNo.trim()
    const { data } = await getAdminAuditLogs(token, params)
    alRaw.value += '操作审计日志 · GET /api/v1/admin/audit-logs\n' + JSON.stringify(data, null, 2)
    if (data.code === 0) alResult.value = data.data
    else alError.value = tipErrorMessage(data)
  } catch (e) {
    alRaw.value += JSON.stringify(e?.response?.data || { error: e.message }, null, 2)
    alError.value = (e?.response?.status ? `HTTP ${e.response.status} · ` : '') + (tipErrorMessage(e?.response?.data) || e.message)
  } finally {
    alLoading.value = false
  }
}

async function handleVoiceCall(scenario = null) {
  let role = vcRole.value
  let phone = vcPhone.value
  let warehouseId = vcWarehouseId.value
  let orderNo = vcOrderNo.value
  let template = vcTemplate.value
  if (scenario === 'hq901') { role = 'HQ'; phone = '13800000001'; warehouseId = '1001'; orderNo = 'O202612220000901'; template = 'WAREHOUSE_ACCEPT_TIMEOUT' }
  if (scenario === 'wh902') { role = 'WAREHOUSE'; phone = '138****8888'; warehouseId = '1001'; orderNo = 'O202612220000902'; template = 'WAREHOUSE_ACCEPT_TIMEOUT' }
  if (scenario === 'idem') { role = 'HQ'; phone = '13800000001'; warehouseId = '1001'; orderNo = 'O202612220000901'; template = 'WAREHOUSE_ACCEPT_TIMEOUT' }
  if (scenario === 'badPhone') { role = 'HQ'; phone = '12345'; warehouseId = '1001'; orderNo = 'O202612220000901'; template = 'WAREHOUSE_ACCEPT_TIMEOUT' }
  if (scenario === 'notFound') { role = 'HQ'; phone = '13800000001'; warehouseId = '1001'; orderNo = 'O999999999'; template = 'WAREHOUSE_ACCEPT_TIMEOUT' }
  if (scenario === 'forbidden') { role = 'CONSUMER'; phone = '13800000001'; warehouseId = '1001'; orderNo = 'O202612220000901'; template = 'WAREHOUSE_ACCEPT_TIMEOUT' }
  if (scenario === 'noToken') { role = 'NONE'; phone = '13800000001'; warehouseId = '1001'; orderNo = 'O202612220000901'; template = 'WAREHOUSE_ACCEPT_TIMEOUT' }
  vcRole.value = role
  vcPhone.value = phone
  vcWarehouseId.value = warehouseId
  vcOrderNo.value = orderNo
  vcTemplate.value = template
  vcLoading.value = true
  vcError.value = ''
  vcDone.value = ''
  vcResult.value = null
  vcRaw.value = ''
  try {
    const token = role === 'NONE' ? '' : (await getMockToken(role, role === 'WAREHOUSE' ? 'W-001' : undefined)).data?.data?.token
    const data = { phone, warehouseId, orderNo, template }
    if (scenario === 'idem') {
      const key = 'vc-web-idem-' + Date.now() + '-' + Math.floor(Math.random() * 1000)
      const first = await createVoiceCall(token, data, key)
      const second = await createVoiceCall(token, data, key)
      vcRaw.value = '首次 · POST /api/v1/voice-calls\n' + JSON.stringify(first.data, null, 2)
        + '\n\n重复同幂等键 · POST /api/v1/voice-calls\n' + JSON.stringify(second.data, null, 2)
      vcResult.value = first.data?.code === 0 ? first.data.data : null
      vcDone.value = second.data?.code === 40903
        ? '幂等生效：重复 Idempotency-Key 返回 40903'
        : tipErrorMessage(second.data)
      if (first.data?.code !== 0) vcError.value = tipErrorMessage(first.data)
    } else {
      const key = 'vc-web-' + Date.now() + '-' + Math.floor(Math.random() * 1000)
      const { data: resp } = await createVoiceCall(token, data, key)
      vcRaw.value = JSON.stringify(resp, null, 2)
      if (resp.code === 0) {
        vcResult.value = resp.data
        vcdId.value = resp.data.id
        vcDone.value = '外呼已发起：' + resp.data.id + '（' + resp.data.phone + '），已同步写入 t_voice_call / t_op_log / t_delivery_escalation_log，履约报表外呼次数 +1'
      } else {
        vcError.value = tipErrorMessage(resp)
      }
    }
  } catch (e) {
    vcRaw.value = JSON.stringify(e?.response?.data || { error: e.message }, null, 2)
    vcError.value = (e?.response?.status ? `HTTP ${e.response.status} · ` : '') + (tipErrorMessage(e?.response?.data) || e.message)
  } finally {
    vcLoading.value = false
  }
}

async function handleVoiceCallDetail(scenario = null) {
  let role = vcdRole.value
  let id = vcdId.value.trim()
  let prefix = ''
  if (scenario === 'createThenGet') { role = 'HQ'; id = '' }
  if (scenario === 'hqById') role = 'HQ'
  if (scenario === 'whOwn') role = 'WAREHOUSE'
  if (scenario === 'whForeign') { role = 'WAREHOUSE'; id = '' }
  if (scenario === 'notFound') { role = 'HQ'; id = 'VC-99999999999-ABCDEF' }
  if (scenario === 'badId') { role = 'HQ'; id = '   ' }
  if (scenario === 'forbidden') role = 'CONSUMER'
  if (scenario === 'noToken') role = 'NONE'
  vcdRole.value = role
  vcdId.value = id
  vcdLoading.value = true
  vcdDone.value = ''
  vcdError.value = ''
  vcdResult.value = null
  vcdRaw.value = ''
  try {
    const userId = role === 'WAREHOUSE' ? (scenario === 'whForeign' ? 'W-002' : 'W-001') : undefined
    const token = role === 'NONE' ? '' : (await getMockToken(role, userId)).data?.data?.token
    if (scenario === 'createThenGet' || scenario === 'whForeign' || (scenario === 'whOwn' && !id)) {
      const hqToken = (await getMockToken('HQ', 'HQ-0001')).data?.data?.token
      const key = 'vc-detail-' + Date.now() + '-' + Math.floor(Math.random() * 1000)
      const created = await createVoiceCall(hqToken, {
        phone: '13800000001', warehouseId: '1001',
        orderNo: 'O202612220000901', template: 'WAREHOUSE_ACCEPT_TIMEOUT'
      }, key)
      if (created.data?.code !== 0) throw new Error(tipErrorMessage(created.data))
      id = created.data.data.id
      vcdId.value = id
      prefix = '先由接口 52 发起外呼 ' + id + '\n\n'
    }
    const { data: resp } = await getVoiceCall(token, id)
    vcdRaw.value = prefix + JSON.stringify(resp, null, 2)
    if (resp.code === 0) {
      vcdResult.value = resp.data
      vcdDone.value = '查询成功：' + resp.data.id + ' · ' + resp.data.status + ' · ' + resp.data.phone
        + '（' + resp.data.durationSeconds + ' 秒，' + resp.data.callAt + '）'
    } else {
      vcdError.value = tipErrorMessage(resp)
    }
  } catch (e) {
    vcdRaw.value = prefix + JSON.stringify(e?.response?.data || { error: e.message }, null, 2)
    vcdError.value = (e?.response?.status ? `HTTP ${e.response.status} · ` : '') + (tipErrorMessage(e?.response?.data) || e.message)
  } finally {
    vcdLoading.value = false
  }
}

async function handleNotification(scenario = null) {
  let role = ntRole.value
  let userId = ntUserId.value
  let template = ntTemplate.value
  let channel = ntChannel.value
  let paramsText = ntParams.value
  if (scenario === 'hqOrder') { role = 'HQ'; userId = 'U202612220001'; template = 'ORDER_DELIVERING'; channel = 'IN_APP'; paramsText = '{"orderNo":"O202612220000904"}' }
  if (scenario === 'custom') { role = 'HQ'; userId = 'HQ-0001'; template = 'CUSTOM_TPL'; channel = 'IN_APP'; paramsText = '{"title":"自定义标题","content":"自定义内容"}' }
  if (scenario === 'system') { role = 'HQ'; userId = 'MKT-001'; template = 'SYSTEM_NOTICE'; channel = 'TEMPLATE_MSG'; paramsText = '{"content":"仓库审核通过"}' }
  if (scenario === 'whSelf') { role = 'WAREHOUSE'; userId = 'W-001'; template = 'WAREHOUSE_ACCEPT_TIMEOUT'; channel = 'IN_APP'; paramsText = '{"orderNo":"O202612220000901"}' }
  if (scenario === 'whForbidden') { role = 'WAREHOUSE'; userId = 'U202612220001'; template = 'ORDER_DELIVERING'; channel = 'IN_APP'; paramsText = '{"orderNo":"O202612220000904"}' }
  if (scenario === 'missing') { role = 'HQ'; userId = ''; template = 'ORDER_DELIVERING'; channel = 'IN_APP'; paramsText = '{}' }
  if (scenario === 'badChannel') { role = 'HQ'; userId = 'U202612220001'; template = 'ORDER_DELIVERING'; channel = 'SMS'; paramsText = '{}' }
  if (scenario === 'idem') { role = 'HQ'; userId = 'U202612220001'; template = 'ORDER_DELIVERING'; channel = 'IN_APP'; paramsText = '{"orderNo":"O202612220000904"}' }
  if (scenario === 'forbidden') { role = 'CONSUMER'; userId = 'U202612220001'; template = 'ORDER_DELIVERING'; channel = 'IN_APP'; paramsText = '{}' }
  if (scenario === 'noToken') { role = 'NONE'; userId = 'U202612220001'; template = 'ORDER_DELIVERING'; channel = 'IN_APP'; paramsText = '{}' }
  ntRole.value = role
  ntUserId.value = userId
  ntTemplate.value = template
  ntChannel.value = channel
  ntParams.value = paramsText
  let params
  try {
    params = JSON.parse(paramsText || '{}')
    if (params === null || typeof params !== 'object' || Array.isArray(params)) throw new Error('must be object')
  } catch (e) {
    ntLoading.value = false
    ntResult.value = null
    ntRaw.value = '{"error":"params must be a JSON object"}'
    ntDone.value = ''
    ntError.value = 'params 需为合法 JSON 对象'
    return
  }
  ntLoading.value = true
  ntDone.value = ''
  ntError.value = ''
  ntResult.value = null
  ntRaw.value = ''
  try {
    const token = role === 'NONE' ? '' : (await getMockToken(role, role === 'WAREHOUSE' ? 'W-001' : undefined)).data?.data?.token
    const data = { userId, template, channel, params }
    if (scenario === 'idem') {
      const key = 'nt-web-idem-' + Date.now() + '-' + Math.floor(Math.random() * 1000)
      const first = await createNotification(token, data, key)
      const second = await createNotification(token, data, key)
      ntRaw.value = '首次 · POST /api/v1/notifications\n' + JSON.stringify(first.data, null, 2)
        + '\n\n重复同幂等键 · POST /api/v1/notifications\n' + JSON.stringify(second.data, null, 2)
      ntResult.value = first.data?.code === 0 ? first.data.data : null
      ntDone.value = second.data?.code === 40903
        ? '幂等生效：重复 Idempotency-Key 返回 40903'
        : tipErrorMessage(second.data)
      if (first.data?.code !== 0) ntError.value = tipErrorMessage(first.data)
    } else {
      const key = 'nt-web-' + Date.now() + '-' + Math.floor(Math.random() * 1000)
      const { data: resp } = await createNotification(token, data, key)
      ntRaw.value = JSON.stringify(resp, null, 2)
      if (resp.code === 0) {
        ntResult.value = resp.data
        ntDone.value = '推送成功：' + resp.data.messageId + '（' + resp.data.channel + ' · ' + resp.data.status + '），已同步写入 t_notification / t_op_log'
      } else {
        ntError.value = tipErrorMessage(resp)
      }
    }
  } catch (e) {
    ntRaw.value = JSON.stringify(e?.response?.data || { error: e.message }, null, 2)
    ntError.value = (e?.response?.status ? `HTTP ${e.response.status} · ` : '') + (tipErrorMessage(e?.response?.data) || e.message)
  } finally {
    ntLoading.value = false
  }
}

async function handleRefresh() {
  refreshing.value = true
  refreshError.value = ''
  refreshResult.value = null
  refreshRaw.value = ''
  try {
    const { data } = await refreshToken(result.value.token, refreshTokenInput.value)
    refreshRaw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      refreshResult.value = data.data
      result.value = { ...result.value, token: data.data.token }
      loadProfile(data.data.token)
    } else {
      refreshError.value = `${data.code} · ${data.message}`
    }
  } catch (e) {
    const body = e.response?.data
    refreshError.value = body ? `${body.code} · ${body.message}` : e.message
    refreshRaw.value = JSON.stringify(body || { error: e.message }, null, 2)
  } finally {
    refreshing.value = false
  }
}

async function handleLogin() {
  loading.value = true
  error.value = ''
  result.value = null
  raw.value = ''
  copied.value = false
  try {
    const { data } = await wxLogin({
      code: code.value,
      ...(referrerId.value ? { referrerId: referrerId.value } : {})
    })
    raw.value = JSON.stringify(data, null, 2)
    if (data.code === 0) {
      result.value = data.data
      loadProfile(data.data.token)
    } else {
      error.value = `${data.code} · ${data.message}`
    }
  } catch (e) {
    const body = e.response?.data
    error.value = body ? `${body.code} · ${body.message}` : e.message
    raw.value = JSON.stringify(body || { error: e.message }, null, 2)
  } finally {
    loading.value = false
  }
}

async function copyToken() {
  if (!result.value?.token) return
  try {
    await navigator.clipboard.writeText(result.value.token)
    copied.value = true
    setTimeout(() => { copied.value = false }, 1500)
  } catch {
    copied.value = false
  }
}
</script>

<template>
  <div class="page">
    <header class="hero">
      <div class="badge">INTERFACE 01 / 56</div>
      <h1>微信登录 <span class="mono">wx-login</span></h1>
      <p>前后端分离调试台 · 后端 Spring Boot 3 · 前端 Vue 3</p>
    </header>

    <div class="endpoint">
      <span class="method">POST</span>
      <span class="path">/api/v1/auth/wx-login</span>
      <span class="scope">C 端 · 免鉴权</span>
    </div>

    <main class="layout">
      <Storefront :token="result?.token" />
      <section class="card">
        <h2>请求参数</h2>
        <label class="field">
          <span>code <em>必填</em></span>
          <input v-model="code" placeholder="模拟 wx.login 返回的临时凭证" />
          <small>开发态由适配器按 code 确定性派生 openid</small>
        </label>
        <label class="field">
          <span>referrerId <em>可选</em></span>
          <input v-model="referrerId" placeholder="太阳码推广码，如 MKT-0088" />
          <small>首次静默绑定，终身有效，重复不覆盖</small>
        </label>
        <button class="btn" :disabled="loading || !code.trim()" @click="handleLogin">
          {{ loading ? '请求中...' : '发起登录' }}
        </button>
        <div class="hint">Header 自动携带 <code>Idempotency-Key</code>（UUID）</div>
      </section>

      <section class="card">
        <h2>响应结果</h2>
        <div v-if="error" class="alert error">{{ error }}</div>
        <template v-if="result">
          <div class="alert success">登录成功 · {{ result.isNewUser ? '新用户已建档' : '老用户直接登录' }}</div>
          <div class="kv">
            <span class="k">userId</span><span class="v mono">{{ result.userId }}</span>
            <span class="k">isNewUser</span><span class="v mono">{{ result.isNewUser }}</span>
            <span class="k">expiresIn</span><span class="v mono">{{ result.expiresIn }} 秒（7 天）</span>
          </div>
          <div class="token-head">
            <span class="k">token</span>
            <button class="mini" @click="copyToken">{{ copied ? '已复制' : '复制' }}</button>
          </div>
          <div class="token mono">{{ result.token }}</div>

          <div class="refresh-box">
            <div class="refresh-title">刷新 JWT <span class="mono">POST /api/v1/auth/refresh</span></div>
            <input v-model="refreshTokenInput" placeholder="refreshToken（可选，留空则用当前 token）" />
            <button class="btn refresh-btn" :disabled="refreshing" @click="handleRefresh">
              {{ refreshing ? '刷新中...' : '刷新 token' }}
            </button>
            <div v-if="refreshError" class="alert error">{{ refreshError }}</div>
            <div v-if="refreshResult" class="alert success">
              已签发新 token · 有效期 {{ refreshResult.expiresIn }} 秒
            </div>
          </div>
        </template>
        <div v-if="!result && !error" class="empty">填写参数后点击「发起登录」</div>
      </section>
    </main>

    <section class="card banner">
      <div class="profile-head">
        <h2>首屏焦点 Banner <span class="mono">GET /api/v1/banners</span></h2>
        <span class="service-tag">C 端 · 免鉴权 · catalog 8083</span>
      </div>
      <div class="hint">按展示位置、ONLINE 状态与生效时间窗口过滤，按 sort_no 升序返回；无需登录即可调试。</div>
      <div class="quick-points">
        <span>展示位置：</span>
        <button class="chip" :class="{ active: bannerPosition === 'HOME_TOP' }" @click="handleBanners('HOME_TOP')">HOME_TOP</button>
        <button class="chip" :class="{ active: bannerPosition === 'HOME_MIDDLE' }" @click="handleBanners('HOME_MIDDLE')">HOME_MIDDLE</button>
        <button class="chip" @click="handleBanners('INVALID')">非法值（验 40001）</button>
      </div>
      <button class="btn banner-btn" :disabled="bannerLoading" @click="handleBanners()">
        {{ bannerLoading ? '查询中...' : '查询 Banner' }}
      </button>
      <div v-if="bannerError" class="alert error">{{ bannerError }}</div>
      <template v-if="bannerResult">
        <div class="alert success">共 {{ bannerResult.length }} 条生效 Banner</div>
        <div v-if="!bannerResult.length" class="empty">该位置暂无生效 Banner</div>
        <div v-else class="fence-list">
          <div v-for="b in bannerResult" :key="b.id" class="fence-item">
            <div class="ni-head"><strong>{{ b.id }} · {{ b.title }}</strong></div>
            <div class="ni-addr mono">imageUrl: {{ b.imageUrl }}</div>
            <div class="ni-addr mono">link: {{ b.link }}</div>
          </div>
        </div>
      </template>
    </section>

    <section class="card products">
      <div class="profile-head">
        <h2>商品瀑布流列表 <span class="mono">GET /api/v1/products</span></h2>
        <span class="service-tag">C 端 · 免鉴权 · catalog 8083</span>
      </div>
      <div class="hint">支持关键词、分类、按仓库可售库存、价格区间过滤与分页；库存按 SPU 汇总 SKU 可售量（&lt;20 为 LOW，0 为 OUT_OF_STOCK）。</div>
      <div class="fence-filters">
        <label class="field"><span>keyword <em>标题/SPU/货架码</em></span><input v-model="productFilters.keyword" placeholder="咖啡" /></label>
        <label class="field"><span>categoryId</span><input v-model="productFilters.categoryId" placeholder="CAT-CAKE" /></label>
        <label class="field"><span>warehouseId <em>可售库存</em></span><input v-model="productFilters.warehouseId" placeholder="1001 / 1002" /></label>
        <label class="field"><span>page / pageSize</span><input v-model.number="productFilters.page" placeholder="1" /></label>
      </div>
      <div class="fence-filters">
        <label class="field"><span>minPrice</span><input v-model="productFilters.minPrice" placeholder="20" /></label>
        <label class="field"><span>maxPrice</span><input v-model="productFilters.maxPrice" placeholder="90" /></label>
        <label class="field"><span>pageSize</span><input v-model.number="productFilters.pageSize" placeholder="20" /></label>
      </div>
      <div class="quick-points">
        <span>快捷场景：</span>
        <button class="chip" @click="handleProducts({ keyword:'', categoryId:'', warehouseId:'', minPrice:'', maxPrice:'', page:1, pageSize:20 })">全部</button>
        <button class="chip" @click="handleProducts({ keyword:'咖啡', categoryId:'', warehouseId:'', minPrice:'', maxPrice:'', page:1 })">关键词 咖啡</button>
        <button class="chip" @click="handleProducts({ keyword:'', categoryId:'CAT-CAKE', warehouseId:'', minPrice:'', maxPrice:'', page:1 })">分类 CAT-CAKE</button>
        <button class="chip" @click="handleProducts({ keyword:'', categoryId:'', warehouseId:'1002', minPrice:'', maxPrice:'', page:1 })">仓库 1002 可售</button>
        <button class="chip" @click="handleProducts({ keyword:'', categoryId:'', warehouseId:'', minPrice:'20', maxPrice:'90', page:1 })">价格 20~90</button>
        <button class="chip" @click="handleProducts({ minPrice:'99', maxPrice:'10', page:1 })">非法价格（验 40001）</button>
      </div>
      <button class="btn banner-btn" :disabled="productLoading" @click="handleProducts()">
        {{ productLoading ? '查询中...' : '查询商品' }}
      </button>
      <div v-if="productError" class="alert error">{{ productError }}</div>
      <template v-if="productResult">
        <div class="alert success">共 {{ productResult.total }} 个商品 · 当前页 {{ productResult.list.length }} 个</div>
        <div v-if="!productResult.list.length" class="empty">无匹配商品</div>
        <div v-else class="fence-list">
          <div v-for="p in productResult.list" :key="p.spuId" class="fence-item">
            <div class="ni-head">
              <strong>{{ p.spuId }} · {{ p.title }}</strong>
              <span class="tag" :class="p.stockStatus === 'AVAILABLE' ? 'tag-ok' : 'tag-off'">{{ p.stockStatus }}</span>
            </div>
            <div class="ni-meta">
              <span class="mono">¥{{ p.price }}</span>
              <span class="mono">原价 ¥{{ p.originalPrice }}</span>
              <span class="mono">货架码 {{ p.shelfCode }}</span>
              <span class="mono">{{ p.isBundle ? '套装' : '单品' }}</span>
            </div>
            <div class="ni-addr mono">{{ p.coverUrl }}</div>
          </div>
        </div>
      </template>
    </section>

    <section class="card detail">
      <div class="profile-head">
        <h2>商品详情 <span class="mono">GET /api/v1/products/{id}</span></h2>
        <span class="service-tag">C 端 · 免鉴权 · catalog 8083</span>
      </div>
      <div class="hint">支持 SPU 编码或数字商品 ID；套装返回 bundleItems 拆解卡片，另含贺卡支持与字数上限。</div>
      <div class="quick-points">
        <span>快捷 ID：</span>
        <button class="chip" @click="handleProductDetail('SPU-1001')">SPU-1001（套装）</button>
        <button class="chip" @click="handleProductDetail('3001')">3001（数字 ID）</button>
        <button class="chip" @click="handleProductDetail('SPU-1003')">SPU-1003（单品）</button>
        <button class="chip" @click="handleProductDetail('SPU-1006')">SPU-1006（LOW）</button>
        <button class="chip" @click="handleProductDetail('SPU-9999')">不存在（验 40401）</button>
      </div>
      <label class="field"><span>id <em>SPU 编码或数字 ID</em></span><input v-model="detailId" placeholder="SPU-1001" /></label>
      <button class="btn banner-btn" :disabled="detailLoading" @click="handleProductDetail()">
        {{ detailLoading ? '查询中...' : '查询商品详情' }}
      </button>
      <div v-if="detailError" class="alert error">{{ detailError }}</div>
      <template v-if="detailResult">
        <div class="alert success">{{ detailResult.spuId }} · {{ detailResult.title }}</div>
        <div class="kv">
          <span class="k">price / originalPrice</span><span class="v mono">¥{{ detailResult.price }} / ¥{{ detailResult.originalPrice }}</span>
          <span class="k">shelfCode / isBundle</span><span class="v mono">{{ detailResult.shelfCode }} / {{ detailResult.isBundle }}</span>
          <span class="k">stockStatus</span><span class="v mono">{{ detailResult.stockStatus }}</span>
          <span class="k">greetingCard</span><span class="v mono">{{ detailResult.supportGreetingCard }} · 上限 {{ detailResult.greetingCardLimit }} 字</span>
        </div>
        <div class="hint" style="margin-top:12px">套装内容物拆解（bundleItems）：</div>
        <div v-if="!detailResult.bundleItems.length" class="empty">该商品非套装，无拆解项</div>
        <div v-else class="fence-list">
          <div v-for="(b, idx) in detailResult.bundleItems" :key="idx" class="fence-item">
            <div class="ni-head"><strong>{{ b.name }} × {{ b.qty }}</strong></div>
            <div class="ni-addr mono">{{ b.imageUrl || '—' }}</div>
          </div>
        </div>
      </template>
    </section>

    <section class="card stock" v-if="result">
      <div class="profile-head">
        <h2>指定仓库实时库存 <span class="mono">GET /api/v1/products/{id}/stock</span></h2>
        <span class="service-tag">C 端 · 需鉴权 · catalog 8083</span>
      </div>
      <div class="hint">使用上方 C 端 token；支持商品数字 ID / SPU 编码 / SKU 编码，汇总该商品下所有 SKU 在指定仓库的 available 与 locked。</div>
      <div class="fence-filters">
        <label class="field"><span>id <em>SPU / 数字 ID / SKU</em></span><input v-model="stockId" placeholder="SPU-1001" /></label>
        <label class="field"><span>warehouseId <em>必填</em></span><input v-model="stockWarehouseId" placeholder="1001" /></label>
      </div>
      <div class="quick-points">
        <span>快捷场景：</span>
        <button class="chip" @click="handleProductStock('SPU-1001', '1001')">SPU-1001 @ 1001</button>
        <button class="chip" @click="handleProductStock('3001', '1002')">3001 @ 1002</button>
        <button class="chip" @click="handleProductStock('SKU-1004-01', '1001')">SKU-1004-01 @ 1001</button>
        <button class="chip" @click="handleProductStock('SPU-1002', '1002')">无库存仓（返回 0）</button>
        <button class="chip" @click="handleProductStock('SPU-9999', '1001')">不存在（验 40401）</button>
      </div>
      <button class="btn banner-btn" :disabled="stockLoading" @click="handleProductStock()">
        {{ stockLoading ? '查询中...' : '查询实时库存' }}
      </button>
      <div v-if="stockError" class="alert error">{{ stockError }}</div>
      <div v-if="stockResult" class="alert success">
        {{ stockResult.warehouseId }} 仓 · {{ stockResult.skuId }} · available={{ stockResult.available }} · locked={{ stockResult.locked }}
      </div>
    </section>

    <section class="card topup" v-if="result">
      <div class="profile-head">
        <h2>满 29 免配送费智能凑单 <span class="mono">POST /api/v1/cart/topup-suggest</span></h2>
        <span class="service-tag">C 端 · 需鉴权 · catalog 8083</span>
      </div>
      <div class="hint">按当前购物车 SKU 金额计算满 29 元差额，按仓库可售库存推荐最接近差额的商品（最多 3 个，排除已购 SPU）。</div>
      <div class="fence-filters">
        <label class="field"><span>items <em>JSON 数组</em></span>
          <textarea v-model="topupItems" rows="3" class="mono"></textarea>
        </label>
        <label class="field"><span>warehouseId</span><input v-model="topupWarehouseId" placeholder="1001" /></label>
      </div>
      <div class="quick-points">
        <span>快捷场景：</span>
        <button class="chip" @click="handleTopupSuggest(TOPUP_SCENARIOS.gap, '1001')">差 9.10（1001）</button>
        <button class="chip" @click="handleTopupSuggest(TOPUP_SCENARIOS.gap, '1002')">1002 仓（仅 1 个推荐）</button>
        <button class="chip" @click="handleTopupSuggest(TOPUP_SCENARIOS.full, '1001')">已满 29（空推荐）</button>
        <button class="chip" @click="handleTopupSuggest(TOPUP_SCENARIOS.empty, '1001')">空 items（验 40001）</button>
      </div>
      <button class="btn banner-btn" :disabled="topupLoading" @click="handleTopupSuggest()">
        {{ topupLoading ? '计算中...' : '计算凑单' }}
      </button>
      <div v-if="topupError" class="alert error">{{ topupError }}</div>
      <template v-if="topupResult">
        <div class="alert success">
          当前 ¥{{ topupResult.currentAmount }} · 门槛 ¥{{ topupResult.threshold }} · 差额 ¥{{ topupResult.gapAmount }} · {{ topupResult.freeDelivery ? '已免配送费' : '还差即可免配送费' }}
        </div>
        <div v-if="!topupResult.suggestions.length" class="empty">无需凑单或该仓无推荐商品</div>
        <div v-else class="fence-list">
          <div v-for="p in topupResult.suggestions" :key="p.spuId" class="fence-item">
            <div class="ni-head"><strong>{{ p.spuId }} · {{ p.title }}</strong><span class="mono">¥{{ p.price }}</span></div>
            <div class="ni-meta"><span class="mono">货架码 {{ p.shelfCode }}</span><span class="mono">{{ p.isBundle ? '套装' : '单品' }}</span><span class="mono">{{ p.stockStatus }}</span></div>
          </div>
        </div>
      </template>
    </section>

    <section class="card greeting" v-if="result">
      <div class="profile-head">
        <h2>手写祝福贺卡 <span class="mono">POST /api/v1/greeting-cards</span></h2>
        <span class="service-tag">C 端 · 需鉴权 · 幂等键必填 · catalog 8083</span>
      </div>
      <div class="hint">提交 1–20 字祝福内容（按 Unicode 码点计），内容随订单快照固化；相同 Idempotency-Key 重复提交返回 40903。</div>
      <div class="fence-filters">
        <label class="field"><span>content <em>1–20 字</em></span><input v-model="cardContent" placeholder="生日快乐，万事顺意" /></label>
        <label class="field"><span>Idempotency-Key <em>必填</em></span>
          <div class="key-row">
            <input v-model="cardKey" placeholder="gc-web-demo-001" />
            <button class="mini" @click="newCardKey()">换 Key</button>
          </div>
        </label>
      </div>
      <div class="quick-points">
        <span>快捷场景：</span>
        <button class="chip" @click="handleGreetingCard('生日快乐', 'gc-demo-ok')">正常 4 字</button>
        <button class="chip" @click="handleGreetingCard('一二三四五六七八九十一二三四五六七八九十', 'gc-demo-20')">20 字边界</button>
        <button class="chip" @click="handleGreetingCard('一二三四五六七八九十一二三四五六七八九十壹', 'gc-demo-21')">21 字超限（40001）</button>
        <button class="chip" @click="handleGreetingCard('', 'gc-demo-empty')">空内容（40001）</button>
      </div>
      <button class="btn banner-btn" :disabled="cardLoading" @click="handleGreetingCard()">
        {{ cardLoading ? '提交中...' : '提交贺卡（再次点击验幂等）' }}
      </button>
      <div v-if="cardError" class="alert error">{{ cardError }}</div>
      <div v-if="cardResult" class="alert success">
        已暂存贺卡：{{ cardResult.saved ? 'saved' : 'unsaved' }} · 字数 {{ cardResult.length }}
      </div>
    </section>

    <section class="card precheck" v-if="result">
      <div class="profile-head">
        <h2>下单预校验 <span class="mono">POST /api/v1/orders/precheck</span></h2>
        <span class="service-tag">C 端 · 需鉴权 · 不锁库存 · trade 8084</span>
      </div>
      <div class="hint">校验价格、库存、配送费、优惠与归属仓库（围栏 + 营业 + 半径 + 库存三重过滤），全程只读不锁库存。</div>
      <div class="fence-filters">
        <label class="field"><span>items <em>JSON 数组</em></span>
          <textarea v-model="precheckItems" rows="3" class="mono"></textarea>
        </label>
        <label class="field"><span>lng / lat</span>
          <div class="key-row">
            <input v-model="precheckLng" placeholder="113.95" />
            <input v-model="precheckLat" placeholder="22.535" />
          </div>
        </label>
      </div>
      <div class="quick-points">
        <span>快捷场景：</span>
        <button class="chip" @click="handlePrecheck(PRECHECK_SCENARIOS.full, '113.95', '22.535')">满 29 免配送费（1001）</button>
        <button class="chip" @click="handlePrecheck(PRECHECK_SCENARIOS.partial, '113.95', '22.535')">未满 29（配送费 5.00）</button>
        <button class="chip" @click="handlePrecheck(PRECHECK_SCENARIOS.full, '114.06', '22.55')">福田坐标（1002 仓）</button>
        <button class="chip" @click="handlePrecheck(PRECHECK_SCENARIOS.insufficient, '113.95', '22.535')">库存不足（40902）</button>
        <button class="chip" @click="handlePrecheck(PRECHECK_SCENARIOS.full, '121.4737', '31.2304')">无可用仓（40401）</button>
        <button class="chip" @click="handlePrecheck(PRECHECK_SCENARIOS.badQty, '113.95', '22.535')">qty=0（40001）</button>
      </div>
      <button class="btn banner-btn" :disabled="precheckLoading" @click="handlePrecheck()">
        {{ precheckLoading ? '校验中...' : '执行预校验' }}
      </button>
      <div v-if="precheckError" class="alert error">{{ precheckError }}</div>
      <template v-if="precheckResult">
        <div class="alert success">
          归属 {{ precheckResult.warehouseId }} · {{ precheckResult.warehouseName }} · {{ precheckResult.etaText }}
        </div>
        <div class="fence-list">
          <div class="fence-item">
            <div class="ni-head"><strong>商品 ¥{{ precheckResult.amount }} + 配送 ¥{{ precheckResult.deliveryFee }} - 优惠 ¥{{ precheckResult.discount }}</strong><span class="mono">应付 ¥{{ precheckResult.payAmount }}</span></div>
            <div class="ni-meta"><span class="mono">pass={{ precheckResult.pass }}</span><span class="mono">只读不锁库存</span></div>
          </div>
        </div>
      </template>
    </section>

    <section class="card create-order" v-if="result">
      <div class="profile-head">
        <h2>核心下单 <span class="mono">POST /api/v1/orders</span></h2>
        <span class="service-tag">C 端 · 需鉴权 · 幂等键必填 · trade 8084</span>
      </div>
      <div class="hint">事务内原子预占库存，固化售价 / 配送补贴 / 20:5:75 分账比例快照；10 分钟未支付自动关单释放库存。重复幂等键返回 40903 及已创建订单。</div>
      <div class="fence-filters">
        <label class="field"><span>items <em>JSON 数组</em></span>
          <textarea v-model="orderItems" rows="3" class="mono"></textarea>
        </label>
        <label class="field"><span>warehouseId / 贺卡</span>
          <div class="key-row">
            <input v-model="orderWarehouseId" placeholder="1001" />
            <input v-model="orderGreetingCard" placeholder="贺卡 ≤20 字" />
          </div>
        </label>
      </div>
      <div class="fence-filters">
        <label class="field"><span>收货人 / 手机号</span>
          <div class="key-row">
            <input v-model="orderReceiver" placeholder="张先生" />
            <input v-model="orderPhone" placeholder="138****8888" />
          </div>
        </label>
        <label class="field"><span>收货经纬度（与预检同步）</span>
          <div class="key-row">
            <input v-model="precheckLng" aria-label="收货经度" placeholder="113.95" />
            <input v-model="precheckLat" aria-label="收货纬度" placeholder="22.54" />
          </div>
        </label>
        <label class="field"><span>详细地址</span><input v-model="orderDetail" placeholder="深圳市南山区科技园南区 A1 栋 1001" /></label>
      </div>
      <div class="fence-filters">
        <label class="field"><span>Idempotency-Key <em>必填</em></span>
          <div class="key-row">
            <input v-model="orderKey" placeholder="ord-web-demo-001" />
            <button class="mini" @click="newOrderKey()">换 Key</button>
          </div>
        </label>
      </div>
      <div class="quick-points">
        <span>快捷场景：</span>
        <button class="chip" @click="handleCreateOrder(ORDER_SCENARIOS.full, 'ord-demo-full', '1001')">满 29 下单</button>
        <button class="chip" @click="handleCreateOrder(ORDER_SCENARIOS.partial, 'ord-demo-partial', '1001')">未满 29（配送费 5）</button>
        <button class="chip" @click="handleCreateOrder(ORDER_SCENARIOS.insufficient, 'ord-demo-oos', '1001')">库存不足（40902）</button>
        <button class="chip" @click="handleCreateOrder(ORDER_SCENARIOS.full, 'ord-demo-full', '1003')">仓库停业（40401）</button>
        <button class="chip" @click="handleCreateOrder(ORDER_SCENARIOS.badQty, 'ord-demo-badqty', '1001')">qty=0（40001）</button>
      </div>
      <button class="btn banner-btn" :disabled="orderLoading" @click="handleCreateOrder()">
        {{ orderLoading ? '下单中...' : '提交订单（再次点击验 40903）' }}
      </button>
      <div v-if="orderError" class="alert error">{{ orderError }}</div>
      <template v-if="orderResult">
        <div class="alert success">
          {{ orderResult.orderNo }} · {{ orderResult.status }} · 快照 {{ orderResult.snapshotId }} · 支付截止 {{ orderResult.payExpireAt }}
        </div>
        <div class="fence-list">
          <div class="fence-item">
            <div class="ni-head"><strong>商品 ¥{{ orderResult.amount }} + 配送 ¥{{ orderResult.deliveryFee }} - 优惠 ¥{{ orderResult.discount }}</strong><span class="mono">实付 ¥{{ orderResult.payAmount }}</span></div>
            <div class="ni-meta"><span class="mono">分账 仓 {{ orderResult.splitRatio?.warehouse }} / 市场 {{ orderResult.splitRatio?.market }} / 总部 {{ orderResult.splitRatio?.hq }}</span></div>
          </div>
        </div>
      </template>
    </section>

    <section class="card order-list" v-if="result">
      <div class="profile-head">
        <h2>当前用户订单列表 <span class="mono">GET /api/v1/orders</span></h2>
        <button class="mini" :disabled="orderListLoading" @click="handleOrderList()">
          {{ orderListLoading ? '加载中...' : '查询订单' }}
        </button>
      </div>
      <div class="fence-filters">
        <label class="field"><span>订单状态（可选）</span>
          <select v-model="orderListStatus">
            <option value="">全部状态</option>
            <option value="PENDING_PAY">PENDING_PAY</option>
            <option value="WAIT_ACCEPT">WAIT_ACCEPT</option>
            <option value="PICKING">PICKING</option>
            <option value="WAIT_PICKUP">WAIT_PICKUP</option>
            <option value="DELIVERING">DELIVERING</option>
            <option value="COMPLETED">COMPLETED</option>
            <option value="CANCELLED">CANCELLED</option>
            <option value="REFUNDING">REFUNDING</option>
            <option value="REFUNDED">REFUNDED</option>
          </select>
        </label>
        <label class="field"><span>page / pageSize</span>
          <div class="key-row">
            <input v-model="orderListPage" placeholder="1" />
            <input v-model="orderListPageSize" placeholder="20" />
          </div>
        </label>
      </div>
      <div class="quick-points">
        <span>快捷场景：</span>
        <button class="chip" @click="handleOrderList('', 1, 20)">全部订单</button>
        <button class="chip" @click="handleOrderList('PENDING_PAY', 1, 20)">待支付</button>
        <button class="chip" @click="handleOrderList('COMPLETED', 1, 20)">已完成（空）</button>
        <button class="chip" @click="handleOrderList('', 2, 1)">分页 page=2</button>
        <button class="chip" @click="handleOrderList('INVALID', 1, 20)">非法状态（40001）</button>
      </div>
      <div v-if="orderListError" class="alert error">{{ orderListError }}</div>
      <template v-if="orderListData">
        <div class="alert success">共 {{ orderListData.total }} 笔订单</div>
        <div class="fence-list">
          <div class="fence-item" v-for="o in orderListData.list" :key="o.orderNo">
            <div class="ni-head"><strong class="mono">{{ o.orderNo }}</strong>
              <span><span class="mono">{{ o.status }}</span>
                <button class="mini" @click="handleOrderDetail(o.orderNo)">查看详情</button></span>
            </div>
            <div class="ni-meta">
              <span class="mono">商品 ¥{{ o.amount }} · 配送 ¥{{ o.deliveryFee }} · 实付 ¥{{ o.payAmount }}</span>
              <span class="mono">快照 {{ o.snapshotId }}</span>
            </div>
            <div class="ni-addr mono">支付截止 {{ o.payExpireAt || '—' }} · 分账 仓 {{ o.splitRatio?.warehouse }} / 市场 {{ o.splitRatio?.market }} / 总部 {{ o.splitRatio?.hq }}</div>
          </div>
          <div class="empty" v-if="!orderListData.list.length">暂无符合条件的订单</div>
        </div>
      </template>
    </section>

    <section class="card order-detail" v-if="result">
      <div class="profile-head">
        <h2>订单详情 <span class="mono">GET /api/v1/orders/{orderNo}</span></h2>
        <button class="mini" :disabled="orderDetailLoading" @click="handleOrderDetail()">
          {{ orderDetailLoading ? '加载中...' : '查询详情' }}
        </button>
      </div>
      <div class="fence-filters">
        <label class="field"><span>订单号</span><input v-model="orderDetailNo" placeholder="O202612221504180001" /></label>
      </div>
      <div class="quick-points">
        <span>快捷场景：</span>
        <button class="chip" @click="handleOrderDetail(orderListData?.list?.[0]?.orderNo || '')">查列表首条</button>
        <button class="chip" @click="handleOrderDetail('O-NOT-EXIST')">不存在订单（40401）</button>
      </div>
      <div v-if="orderDetailError" class="alert error">{{ orderDetailError }}</div>
      <template v-if="orderDetailData">
        <div class="alert success">
          {{ orderDetailData.orderNo }} · {{ orderDetailData.statusText }}（{{ orderDetailData.status }}）· 实付 ¥{{ orderDetailData.payAmount }}
        </div>
        <div class="fence-list">
          <div class="fence-item">
            <div class="ni-head"><strong>快照 {{ orderDetailData.snapshotId }}</strong><span class="mono">仓库 {{ orderDetailData.warehouseId }}</span></div>
            <div class="ni-meta">
              <span class="mono">商品 ¥{{ orderDetailData.amount }} · 配送 ¥{{ orderDetailData.deliveryFee }} · 优惠 ¥{{ orderDetailData.discount }}</span>
              <span class="mono">创建 {{ orderDetailData.createdAt }} · 支付截止 {{ orderDetailData.payExpireAt || '—' }}</span>
            </div>
            <div class="ni-addr mono">地址 {{ orderDetailData.address?.receiver }} {{ orderDetailData.address?.phone }} · {{ orderDetailData.address?.detail }}</div>
            <div class="ni-addr mono">贺卡 {{ orderDetailData.greetingCard || '—' }} · 分账 仓 {{ orderDetailData.splitRatio?.warehouse }} / 市场 {{ orderDetailData.splitRatio?.market }} / 总部 {{ orderDetailData.splitRatio?.hq }}</div>
          </div>
          <div class="fence-item" v-for="it in orderDetailData.items" :key="it.skuId">
            <div class="ni-head"><strong>{{ it.title }}</strong><span class="mono">{{ it.skuId }} × {{ it.qty }}</span></div>
            <div class="ni-meta"><span class="mono">{{ it.spuId }} · 单价 ¥{{ it.price }} · 小计 ¥{{ it.amount }}</span></div>
          </div>
        </div>
      </template>
    </section>

    <section class="card pay-order" v-if="result">
      <div class="profile-head">
        <h2>发起支付 <span class="mono">POST /api/v1/orders/{orderNo}/pay</span></h2>
        <button class="mini" :disabled="payLoading" @click="handlePayOrder()">
          {{ payLoading ? '请求中...' : '发起支付' }}
        </button>
      </div>
      <div class="fence-filters">
        <label class="field"><span>订单号</span><input v-model="payOrderNo" placeholder="先下单或从列表填入" /></label>
        <label class="field"><span>channel</span>
          <select v-model="payChannel">
            <option value="WECHAT_PAY">WECHAT_PAY</option>
            <option value="ALIPAY">ALIPAY（验 40001）</option>
          </select>
        </label>
      </div>
      <div class="quick-points">
        <span>快捷场景：</span>
        <button class="chip" @click="handlePayOrder(orderListData?.list?.[0]?.orderNo || '')">用列表首条支付</button>
        <button class="chip" @click="handlePayOrder(orderDetailData?.orderNo || '')">用当前详情订单</button>
        <button class="chip" @click="handlePayOrder('O-NOT-EXIST')">不存在订单（40401）</button>
      </div>
      <div v-if="payError" class="alert error">{{ payError }}</div>
      <template v-if="payResult">
        <div class="alert success">
          支付单 {{ payResult.payNo }} · 再次点击同一订单返回同一支付单（幂等）
        </div>
        <div class="fence-list">
          <div class="fence-item">
            <div class="ni-head"><strong>小程序支付参数（开发态 mock 签名）</strong></div>
            <div class="ni-meta" v-for="(v, k) in payResult.paymentParams" :key="k"><span class="mono">{{ k }} = {{ v }}</span></div>
          </div>
        </div>
      </template>
    </section>

    <section class="card cancel-order" v-if="result">
      <div class="profile-head">
        <h2>取消订单 <span class="mono">POST /api/v1/orders/{orderNo}/cancel</span></h2>
        <button class="mini" :disabled="cancelLoading" @click="handleCancelOrder()">
          {{ cancelLoading ? '处理中...' : '取消订单' }}
        </button>
      </div>
      <div class="fence-filters">
        <label class="field"><span>订单号</span><input v-model="cancelOrderNo" placeholder="仅 PENDING_PAY / WAIT_ACCEPT 可取消" /></label>
        <label class="field"><span>取消原因（可选）</span><input v-model="cancelReason" placeholder="默认 USER_CANCELLED" /></label>
      </div>
      <div class="quick-points">
        <span>快捷场景：</span>
        <button class="chip" @click="handleCancelOrder(orderDetailData?.orderNo || '')">取消当前详情订单</button>
        <button class="chip" @click="handleCancelOrder(orderListData?.list?.[0]?.orderNo || '')">取消列表首条</button>
        <button class="chip" @click="handleCancelOrder('O-NOT-EXIST')">不存在订单（40401）</button>
      </div>
      <div v-if="cancelError" class="alert error">{{ cancelError }}</div>
      <div v-if="cancelResult" class="alert success">
        {{ cancelResult.orderNo }} · {{ cancelResult.status }} · 库存预占释放 {{ cancelResult.released ? '成功' : '未释放' }}
      </div>
    </section>

    <section class="card refund-order" v-if="result">
      <div class="profile-head">
        <h2>申请退款 <span class="mono">POST /api/v1/orders/{orderNo}/refund</span></h2>
        <button class="mini" :disabled="refundLoading" @click="handleRefundOrder()">
          {{ refundLoading ? '提交中...' : '提交退款申请' }}
        </button>
      </div>
      <div class="fence-filters">
        <label class="field"><span>订单号</span><input v-model="refundOrderNo" placeholder="O202612220000901" /></label>
        <label class="field"><span>退款原因 <em>必填</em></span><input v-model="refundReason" placeholder="商品破损" /></label>
      </div>
      <div class="fence-filters">
        <label class="field"><span>退款金额（可选，默认全额）</span><input v-model="refundAmount" placeholder="如 10.00" /></label>
        <label class="field"><span>凭证图片 URL（逗号分隔，≤9 张）</span><input v-model="refundEvidence" placeholder="https://img.example.com/1.jpg" /></label>
      </div>
      <div class="fence-filters">
        <label class="field"><span>Idempotency-Key（可选）</span>
          <div class="key-row">
            <input v-model="refundKey" placeholder="不传则不做幂等去重" />
            <button class="mini" @click="refundKey = 'rf-web-' + Date.now()">换 Key</button>
          </div>
        </label>
      </div>
      <div class="quick-points">
        <span>快捷场景：</span>
        <button class="chip" @click="handleRefundOrder('O202612220000901', '商品破损', '', 'https://img.example.com/1.jpg,https://img.example.com/2.jpg', '')">全额退款（901）</button>
        <button class="chip" @click="handleRefundOrder('O202612220000902', '少件', '10.00', '', 'rf-demo-partial')">部分退款（902）</button>
        <button class="chip" @click="handleRefundOrder('O202612220000902', '少件', '10.00', '', 'rf-demo-partial')">重复幂等键（40903）</button>
        <button class="chip" @click="handleRefundOrder('O202612220000903', '签收后质量问题', '', '', '')">已完成订单（903）</button>
        <button class="chip" @click="handleRefundOrder('O202612220000901', '', '', '', '')">缺 reason（40001）</button>
      </div>
      <div v-if="refundError" class="alert error">{{ refundError }}</div>
      <div v-if="refundResult" class="alert success">
        {{ refundResult.orderNo }} · {{ refundResult.status }} · 退款单 {{ refundResult.refundNo }} · 金额 ¥{{ refundResult.amount }}
      </div>
    </section>

    <section class="card receipt-order" v-if="result">
      <div class="profile-head">
        <h2>确认签收 <span class="mono">POST /api/v1/orders/{orderNo}/confirm-receipt</span></h2>
        <button class="mini" :disabled="receiptLoading" @click="handleConfirmReceipt()">
          {{ receiptLoading ? '处理中...' : '确认签收' }}
        </button>
      </div>
      <div class="fence-filters">
        <label class="field"><span>订单号</span><input v-model="receiptOrderNo" placeholder="O202612220000904" /></label>
        <label class="field"><span>操作身份</span>
          <select v-model="receiptRole">
            <option value="CONSUMER">CONSUMER（仅本人）</option>
            <option value="RIDER">RIDER（骑手）</option>
            <option value="HQ">HQ（验 40301）</option>
          </select>
        </label>
      </div>
      <div class="quick-points">
        <span>快捷场景：</span>
        <button class="chip" @click="handleConfirmReceipt('O202612220000904', 'RIDER')">骑手签收 904</button>
        <button class="chip" @click="handleConfirmReceipt('O202612220000904', 'CONSUMER')">用户重复签收（幂等）</button>
        <button class="chip" @click="handleConfirmReceipt('O202612220000901', 'CONSUMER')">WAIT_ACCEPT 不可签收（40901）</button>
        <button class="chip" @click="handleConfirmReceipt('O202612220000904', 'HQ')">HQ 越权（40301）</button>
      </div>
      <div v-if="receiptError" class="alert error">{{ receiptError }}</div>
      <div v-if="receiptResult" class="alert success">
        {{ receiptResult.orderNo }} · {{ receiptResult.status }} · 清分记账 {{ receiptResult.settlementTriggered ? '已触发' : '未触发' }}（{{ receiptResult.ledgerCount }} 条流水，24h 后自动分账）
      </div>
    </section>

    <section class="card status-log" v-if="result">
      <div class="profile-head">
        <h2>订单状态机流转日志 <span class="mono">GET /api/v1/orders/{orderNo}/status-log</span></h2>
        <button class="mini" :disabled="statusLogLoading" @click="handleStatusLog()">
          {{ statusLogLoading ? '查询中...' : '查询日志' }}
        </button>
      </div>
      <div class="fence-filters">
        <label class="field"><span>订单号</span><input v-model="statusLogOrderNo" placeholder="O202612220000903" /></label>
        <label class="field"><span>调试身份</span>
          <select v-model="statusLogTokenRole">
            <option value="HQ">HQ（后台审计）</option>
            <option value="CONSUMER">CONSUMER（验 40301）</option>
          </select>
        </label>
      </div>
      <div class="quick-points">
        <span>快捷场景：</span>
        <button class="chip" @click="handleStatusLog('O202612220000903', 'HQ')">已完成订单 903（5 条流转）</button>
        <button class="chip" @click="handleStatusLog('O202612220000904', 'HQ')">配送中 904（4 条流转）</button>
        <button class="chip" @click="handleStatusLog('O202612220000901', 'HQ')">待接单 901（2 条流转）</button>
        <button class="chip" @click="handleStatusLog('O202612220000903', 'CONSUMER')">C 端越权（40301）</button>
        <button class="chip" @click="handleStatusLog('O-NOT-EXIST', 'HQ')">不存在订单（40401）</button>
      </div>
      <div v-if="statusLogError" class="alert error">{{ statusLogError }}</div>
      <div v-if="statusLogResult" class="fence-list">
        <div class="alert success">共 {{ statusLogResult.total }} 条状态流转记录（按时间正序）</div>
        <div v-for="(item, idx) in statusLogResult.list" :key="idx" class="fence-item">
          <div class="ni-head">
            <span class="mono">{{ item.fromStatus || '—' }} → {{ item.toStatus }}</span>
            <span class="ni-id">{{ item.createdAt }}</span>
          </div>
          <div class="ni-meta"><span class="tag tag-ok">{{ item.operator }}</span><span>{{ item.remark || '—' }}</span></div>
        </div>
      </div>
    </section>

    <section class="card payment-callback">
      <div class="profile-head">
        <h2>支付结果回调 <span class="mono">POST /api/v1/callbacks/payment</span></h2>
        <button class="mini" :disabled="callbackLoading" @click="handlePaymentCallback()">
          {{ callbackLoading ? '处理中...' : '发起回调' }}
        </button>
      </div>
      <div class="fence-filters">
        <label class="field"><span>支付单号 payNo</span><input v-model="callbackPayNo" placeholder="P20261222..." /></label>
        <label class="field"><span>订单号 orderNo</span><input v-model="callbackOrderNo" placeholder="O20261222..." /></label>
        <label class="field"><span>实付金额 amount</span><input v-model="callbackAmount" placeholder="29.90" /></label>
        <label class="field"><span>结果 result</span>
          <select v-model="callbackResult">
            <option value="SUCCESS">SUCCESS</option>
            <option value="FAIL">FAIL</option>
          </select>
        </label>
      </div>
      <div class="quick-points">
        <span>快捷场景：</span>
        <button class="chip" @click="handlePaymentCallback('VALID', true)">一键造单并合法回调</button>
        <button class="chip" @click="handlePaymentCallback('DUPLICATE')">重复回调（幂等固定成功）</button>
        <button class="chip" @click="handlePaymentCallback('INVALID_SIGN')">错误签名（固定成功 + 落库）</button>
        <button class="chip" @click="handlePaymentCallback('EXPIRED_TS')">过期时间戳（&gt;5min）</button>
        <button class="chip" @click="handlePaymentCallback('AMOUNT_MISMATCH')">金额不一致（IGNORED）</button>
        <button class="chip" @click="handlePaymentCallback('FAIL', true)">支付失败 FAIL</button>
      </div>
      <div v-if="callbackError" class="alert error">{{ callbackError }}</div>
      <div v-if="callbackDone" class="alert success">{{ callbackDone }}</div>
      <p class="hint-inline">三方免鉴权，签名由 /mock/callback-sign 按 HMAC-SHA256(timestamp+payNo+orderNo+result+amount) 生成；验签失败/重复回调/金额不一致均返回固定 {code:0,message:"success"} 并落 t_callback_log。</p>
    </section>

    <section class="card refund-callback">
      <div class="profile-head">
        <h2>退款结果回调 <span class="mono">POST /api/v1/callbacks/refund</span></h2>
        <button class="mini" :disabled="refundCallbackLoading" @click="handleRefundCallback()">
          {{ refundCallbackLoading ? '处理中...' : '发起回调' }}
        </button>
      </div>
      <div class="fence-filters">
        <label class="field"><span>退款单号 refundNo</span><input v-model="refundCallbackNo" placeholder="R20261222..." /></label>
        <label class="field"><span>订单号 orderNo</span><input v-model="refundCallbackOrderNo" placeholder="O20261222..." /></label>
        <label class="field"><span>退款金额 amount</span><input v-model="refundCallbackAmount" placeholder="29.90" /></label>
        <label class="field"><span>结果 result</span>
          <select v-model="refundCallbackResult">
            <option value="SUCCESS">SUCCESS</option>
            <option value="FAIL">FAIL</option>
          </select>
        </label>
      </div>
      <div class="quick-points">
        <span>快捷场景：</span>
        <button class="chip" @click="handleRefundCallback('VALID', true)">一键合法回调 + V2 分账回退</button>
        <button class="chip" @click="handleRefundCallback('DUPLICATE')">重复回调（幂等固定成功）</button>
        <button class="chip" @click="handleRefundCallback('INVALID_SIGN')">错误签名（固定成功 + 落库）</button>
        <button class="chip" @click="handleRefundCallback('EXPIRED_TS')">过期时间戳（&gt;5min）</button>
        <button class="chip" @click="handleRefundCallback('AMOUNT_MISMATCH')">金额不一致（IGNORED）</button>
        <button class="chip" @click="handleRefundCallback('PAYMENT_SIGN_REPLAY')">支付签名跨类型重放</button>
        <button class="chip" @click="handleRefundCallback('FAIL', true)">退款失败 FAIL（恢复订单）</button>
      </div>
      <div v-if="refundCallbackError" class="alert error">{{ refundCallbackError }}</div>
      <div v-if="refundCallbackDone" class="alert success">{{ refundCallbackDone }}</div>
      <p class="hint-inline">三方免鉴权，退款签名含 REFUND 类型前缀（/mock/refund-callback-sign，HMAC-SHA256(timestamp+REFUND+refundNo+orderNo+result+amount)）；SUCCESS 时按订单快照比例（20:5:75）生成 t_profit_share_rollback 回退明细并冲销清分记账。</p>
    </section>

    <section class="card delivery-create">
      <div class="profile-head">
        <h2>创建三方跑腿配送单 <span class="mono">POST /api/v1/deliveries</span></h2>
        <button class="mini" :disabled="deliveryLoading" @click="handleCreateDelivery()">
          {{ deliveryLoading ? '发单中...' : '发起发单' }}
        </button>
      </div>
      <div class="fence-filters">
        <label class="field"><span>订单号 orderNo</span><input v-model="deliveryOrderNo" placeholder="O20261222..." /></label>
        <label class="field"><span>指定运力 provider</span>
          <select v-model="deliveryProvider">
            <option value="">按路由策略（PAOTUI-A → PAOTUI-B）</option>
            <option value="PAOTUI-A">PAOTUI-A</option>
            <option value="PAOTUI-B">PAOTUI-B</option>
          </select>
        </label>
        <label class="field"><span>调用身份</span>
          <select v-model="deliveryRole">
            <option value="HQ">HQ（内部/后台）</option>
            <option value="CONSUMER">CONSUMER（C 端越权）</option>
          </select>
        </label>
        <label class="field"><span>开发态失败注入 X-Mock-Fail-Provider</span>
          <select v-model="deliveryFailProvider">
            <option value="">不注入（正常发单）</option>
            <option value="PRIMARY">PRIMARY（主运力失败）</option>
            <option value="ALL">ALL（全部运力失败）</option>
          </select>
        </label>
      </div>
      <div class="fence-filters">
        <label class="field"><span>仓库取货地址 pickupAddress</span><textarea rows="3" v-model="deliveryPickupJson" class="mono"></textarea></label>
        <label class="field"><span>用户收货地址 deliveryAddress</span><textarea rows="3" v-model="deliveryDropJson" class="mono"></textarea></label>
      </div>
      <div class="quick-points">
        <span>快捷场景：</span>
        <button class="chip" @click="handleCreateDelivery('normal')">正常发单（主运力）</button>
        <button class="chip" @click="handleCreateDelivery('failover')">主运力失败切备用（3 次尝试）</button>
        <button class="chip" @click="handleCreateDelivery('allFail')">全部运力失败（503 / 50002）</button>
        <button class="chip" @click="handleCreateDelivery('pinnedFail')">指定运力失败（无备用）</button>
        <button class="chip" @click="handleCreateDelivery('duplicate')">重复发单（幂等返回）</button>
        <button class="chip" @click="handleCreateDelivery('forbidden')">CONSUMER 越权（40301）</button>
      </div>
      <div v-if="deliveryError" class="alert error">{{ deliveryError }}</div>
      <div v-if="deliveryResult" class="alert success">
        {{ deliveryResult.deliveryNo }} · {{ deliveryResult.provider }} · {{ deliveryResult.status }}
        · ETA {{ deliveryResult.etaMinutes }} 分钟 · 运费 {{ deliveryResult.fee }}
        · 尝试 {{ deliveryResult.attempts }} 次{{ deliveryResult.switched ? '（已切换备用运力）' : '' }}
      </div>
      <p class="hint-inline">内部/后台 @RequireRole(HQ)；主运力 PAOTUI-A 每次失败自动重试 2 次后切备用 PAOTUI-B，全部失败返回 50002 / HTTP 503；同一订单已有有效配送单时幂等返回，尝试明细落 t_delivery_attempt。</p>
    </section>

    <section class="card delivery-track">
      <div class="profile-head">
        <h2>骑手实时轨迹与送达倒计时 <span class="mono">GET /api/v1/deliveries/{deliveryNo}/track</span></h2>
        <button class="mini" :disabled="trackLoading" @click="handleDeliveryTrack()">
          {{ trackLoading ? '查询中...' : '查询轨迹' }}
        </button>
      </div>
      <div class="fence-filters">
        <label class="field"><span>配送单号 deliveryNo</span><input v-model="trackDeliveryNo" placeholder="D20261222..." /></label>
        <label class="field"><span>调用身份</span>
          <select v-model="trackRole">
            <option value="CONSUMER">CONSUMER（C 端下单用户）</option>
            <option value="HQ">HQ（后台越权）</option>
          </select>
        </label>
      </div>
      <div class="quick-points">
        <span>快捷场景：</span>
        <button class="chip" @click="handleDeliveryTrack('delivering')">配送中（动态打点 + 12 分钟倒计时）</button>
        <button class="chip" @click="handleDeliveryTrack('waiting')">待接单（无轨迹）</button>
        <button class="chip" @click="handleDeliveryTrack('signed')">已签收（历史 3 点轨迹）</button>
        <button class="chip" @click="handleDeliveryTrack('forbidden')">HQ 越权（40301）</button>
        <button class="chip" @click="handleDeliveryTrack('notFound')">不存在配送单（40401）</button>
      </div>
      <div v-if="trackError" class="alert error">{{ trackError }}</div>
      <div v-if="trackResult" class="alert success">
        {{ trackResult.deliveryNo }} · {{ trackResult.status }} · 预计送达 {{ trackResult.etaAt }}
        · 剩余 {{ trackResult.remainMinutes }} 分钟 · 骑手 {{ trackResult.rider?.name || '待分配' }} {{ trackResult.rider?.phoneMasked || '' }}
      </div>
      <div v-if="trackResult" class="fence">
        <div class="ni-meta">
          <span class="tag tag-ok">当前坐标</span>
          <span class="mono">{{ trackResult.currentLocation ? `(${trackResult.currentLocation.lng}, ${trackResult.currentLocation.lat})` : '—' }}</span>
          <span class="tag tag-ok">轨迹点</span><span>{{ trackResult.track?.length || 0 }} 个</span>
        </div>
        <div v-for="(pt, idx) in trackResult.track" :key="idx" class="fence-item">
          <div class="ni-head">
            <span class="mono">#{{ idx + 1 }} ({{ pt.lng }}, {{ pt.lat }})</span>
            <span class="ni-id">{{ pt.at }}</span>
          </div>
        </div>
      </div>
      <p class="hint-inline">C 端 @RequireRole(CONSUMER) 且按订单 user_id 隔离；轨迹优先读 t_delivery.track_json，开发态样例按 ETA 倒计时动态插值生成打点（前端地图可直接按 track 数组描点）。</p>
    </section>

    <section class="card delivery-tip">
      <div class="profile-head">
        <h2>发单超时自动小额加价 <span class="mono">POST /api/v1/deliveries/{deliveryNo}/tip</span></h2>
        <button class="mini" :disabled="tipLoading" @click="handleDeliveryTip()">
          {{ tipLoading ? '加价中...' : '发起加价' }}
        </button>
      </div>
      <div class="fence-filters">
        <label class="field"><span>配送单号 deliveryNo</span><input v-model="tipDeliveryNo" placeholder="D20261222..." /></label>
        <label class="field"><span>追加小费 amount（配置中心下发）</span><input v-model="tipAmount" placeholder="0.01 ~ 5.00" /></label>
        <label class="field"><span>调用身份</span>
          <select v-model="tipRole">
            <option value="HQ">HQ（内部定时任务/后台）</option>
            <option value="CONSUMER">CONSUMER（C 端越权）</option>
            <option value="">不传 Token（未鉴权）</option>
          </select>
        </label>
        <label class="field"><span>Idempotency-Key（可选）</span><input v-model="tipKey" placeholder="留空则不做持久化幂等" /></label>
      </div>
      <div class="quick-points">
        <span>快捷场景：</span>
        <button class="chip" @click="handleDeliveryTip('normal')">正常加价（¥2.00）</button>
        <button class="chip" @click="handleDeliveryTip('idempotent')">同 key 重复（幂等不累加）</button>
        <button class="chip" @click="handleDeliveryTip('limit')">连续加价触发累计上限</button>
        <button class="chip" @click="handleDeliveryTip('amountOut')">超出单次上限（40001）</button>
        <button class="chip" @click="handleDeliveryTip('badAmount')">非法金额（40001）</button>
        <button class="chip" @click="handleDeliveryTip('signed')">已签收不可加价（40901）</button>
        <button class="chip" @click="handleDeliveryTip('notFound')">不存在配送单（40401）</button>
        <button class="chip" @click="handleDeliveryTip('forbidden')">CONSUMER 越权（40301）</button>
        <button class="chip" @click="handleDeliveryTip('unauth')">无 Token（40101）</button>
      </div>
      <div v-if="tipError" class="alert error">{{ tipError }}</div>
      <div v-if="tipDone" class="alert success">{{ tipDone }}</div>
      <p class="hint-inline">内部 @RequireRole(HQ)；amount 由配置中心下发并受 o2o.delivery.tip 阈值约束（单次 ¥0.01–¥5.00、单笔累计 ¥20.00）。仅未终结配送单可加价，累加至 t_delivery.tip_amount 并落 t_delivery_tip_log 审计，响应固定 {code:0,message:"success"}。</p>
    </section>

    <section class="card delivery-escalate">
      <div class="profile-head">
        <h2>聚合配送超时治理 <span class="mono">POST /api/v1/deliveries/{deliveryNo}/escalate</span></h2>
        <button class="mini" :disabled="escLoading" @click="handleEscalate()">
          {{ escLoading ? '治理中...' : '触发治理' }}
        </button>
      </div>
      <div class="fence-filters">
        <label class="field"><span>配送单号 deliveryNo</span><input v-model="escDeliveryNo" placeholder="D20261222..." /></label>
        <label class="field"><span>动作 action</span>
          <select v-model="escAction" @change="escReason = escAction === 'AUTO_CHECK' ? 'SCHEDULED' : escAction === 'VOICE_CALL' ? 'WAREHOUSE_TIMEOUT' : 'RIDER_TIMEOUT'">
            <option value="AUTO_CHECK">AUTO_CHECK（检查到期动作）</option>
            <option value="VOICE_CALL">VOICE_CALL（语音外呼）</option>
            <option value="ADD_TIP">ADD_TIP（追加小费）</option>
            <option value="SWITCH_PROVIDER">SWITCH_PROVIDER（切换备用运力）</option>
            <option value="UNKNOWN">UNKNOWN（非法动作）</option>
          </select>
        </label>
        <label class="field"><span>原因 reason</span>
          <select v-model="escReason">
            <option value="SCHEDULED">SCHEDULED（按服务端时间检查）</option>
            <option value="WAREHOUSE_TIMEOUT">WAREHOUSE_TIMEOUT（仓库接单超时）</option>
            <option value="RIDER_TIMEOUT">RIDER_TIMEOUT（骑手发单超时）</option>
          </select>
        </label>
        <label class="field"><span>调用身份</span>
          <select v-model="escRole">
            <option value="HQ">HQ（内部/后台）</option>
            <option value="CONSUMER">CONSUMER（C 端越权）</option>
            <option value="">不传 Token（未鉴权）</option>
          </select>
        </label>
      </div>
      <div class="fence-filters">
        <label class="field"><span>Idempotency-Key（可选）</span><input v-model="escKey" placeholder="留空自动生成新的 UUID" /></label>
        <label class="field"><span>备用运力失败注入 X-Mock-Fail-Provider</span>
          <select v-model="escFailProvider">
            <option value="">不注入（切换成功）</option>
            <option value="PAOTUI-B">PAOTUI-B（备用运力不可用）</option>
            <option value="ALL">ALL（全部运力失败）</option>
          </select>
        </label>
      </div>
      <div class="quick-points">
        <span>快捷场景：</span>
        <button class="chip" @click="handleEscalate('voiceCall')">仓库超时语音外呼</button>
        <button class="chip" @click="handleEscalate('addTip')">骑手超时加价（¥2.00）</button>
        <button class="chip" @click="handleEscalate('switchProvider')">切换备用运力（A→B）</button>
        <button class="chip" @click="handleEscalate('switchAgain')">已是备用再切（40901）</button>
        <button class="chip" @click="handleEscalate('switchFail')">备用运力不可用（50002）</button>
        <button class="chip" @click="handleEscalate('idempotent')">同 key 重复治理（幂等）</button>
        <button class="chip" @click="handleEscalate('mismatch')">动作与原因不匹配（40001）</button>
        <button class="chip" @click="handleEscalate('badAction')">非法 action（40001）</button>
        <button class="chip" @click="handleEscalate('signed')">已签收配送单（40901）</button>
        <button class="chip" @click="handleEscalate('notFound')">不存在配送单（40401）</button>
        <button class="chip" @click="handleEscalate('forbidden')">CONSUMER 越权（40301）</button>
        <button class="chip" @click="handleEscalate('unauth')">无 Token（40101）</button>
      </div>
      <div v-if="escError" class="alert error">{{ escError }}</div>
      <div v-if="escDone" class="alert success">{{ escDone }}</div>
      <p class="hint-inline">内部 @RequireRole(HQ)；按框架 §6.4 校验动作与原因组合（WAREHOUSE_TIMEOUT→VOICE_CALL，RIDER_TIMEOUT→ADD_TIP/SWITCH_PROVIDER）。治理流水落 t_delivery_escalation_log，切换运力同步更新 t_delivery.provider 与 t_delivery_attempt；响应固定 {code:0,message:"success"}。</p>
    </section>

    <section class="card delivery-callback">
      <div class="profile-head">
        <h2>配送状态与轨迹回调 <span class="mono">POST /api/v1/callbacks/delivery</span></h2>
        <button class="mini" :disabled="dcLoading" @click="handleDeliveryCallback()">
          {{ dcLoading ? '回调中...' : '发送回调' }}
        </button>
      </div>
      <div class="fence-filters">
        <label class="field"><span>配送单号 deliveryNo</span><input v-model="dcDeliveryNo" placeholder="D20261222..." /></label>
        <label class="field"><span>配送状态 status</span>
          <select v-model="dcStatus">
            <option value="ACCEPTED">ACCEPTED（已接单）</option>
            <option value="PICKED">PICKED（已取货）</option>
            <option value="DELIVERING">DELIVERING（配送中）</option>
            <option value="SIGNED">SIGNED（已签收）</option>
            <option value="CANCELLED">CANCELLED（已取消）</option>
          </select>
        </label>
        <label class="field"><span>发生时间 occurredAt（可选）</span><input v-model="dcOccurredAt" placeholder="yyyy-MM-dd HH:mm:ss，留空取当前" /></label>
        <label class="field"><span>轨迹坐标 lng / lat（可选）</span>
          <div class="key-row">
            <input v-model="dcLng" placeholder="lng" />
            <input v-model="dcLat" placeholder="lat" />
          </div>
        </label>
      </div>
      <div class="quick-points">
        <span>快捷场景：</span>
        <button class="chip" @click="handleDeliveryCallback('fullFlow')">一键全链路（ACCEPTED→SIGNED）</button>
        <button class="chip" @click="handleDeliveryCallback('accepted')">ACCEPTED（接单）</button>
        <button class="chip" @click="handleDeliveryCallback('picked')">PICKED（取货）</button>
        <button class="chip" @click="handleDeliveryCallback('delivering')">DELIVERING（配送中）</button>
        <button class="chip" @click="handleDeliveryCallback('signed')">SIGNED（签收 + 清分）</button>
        <button class="chip" @click="handleDeliveryCallback('cancelled')">CANCELLED（取消配送）</button>
        <button class="chip" @click="handleDeliveryCallback('duplicate')">重复回调（幂等忽略）</button>
        <button class="chip" @click="handleDeliveryCallback('invalidSign')">错误签名（落库告警）</button>
        <button class="chip" @click="handleDeliveryCallback('expiredTs')">过期时间戳（&gt;5min）</button>
        <button class="chip" @click="handleDeliveryCallback('replayPaySign')">支付签名跨类型重放</button>
        <button class="chip" @click="handleDeliveryCallback('stateConflict')">状态冲突（已签收）</button>
        <button class="chip" @click="handleDeliveryCallback('notFound')">不存在配送单</button>
      </div>
      <div v-if="dcError" class="alert error">{{ dcError }}</div>
      <div v-if="dcDone" class="alert success">{{ dcDone }}</div>
      <p class="hint-inline">跑腿平台免鉴权，HMAC-SHA256 验签（/mock/delivery-callback-sign，canonical 含 DELIVERY 类型前缀：timestamp + DELIVERY + deliveryNo + status + occurredAt + lng + lat）。验签失败/重复/异常均返回固定成功响应并落 t_callback_log；状态与轨迹更新 t_delivery，SIGNED 驱动订单至 COMPLETED 并按快照 20:5:75 触发清分。</p>
    </section>

    <section class="card settlement-ledger">
      <div class="profile-head">
        <h2>清分流水明细 <span class="mono">GET /api/v1/settlements/ledger</span></h2>
        <button class="mini" :disabled="slLoading" @click="handleSettlementLedger()">
          {{ slLoading ? '查询中...' : '查询流水' }}
        </button>
      </div>
      <div class="fence-filters">
        <label class="field"><span>鉴权身份</span>
          <select v-model="slRole">
            <option value="HQ">HQ（后台 / 联营商）</option>
            <option value="CONSUMER">CONSUMER（越权验证）</option>
            <option value="">无 Token（40101）</option>
          </select>
        </label>
        <label class="field"><span>清分主体 partyType</span>
          <select v-model="slPartyType">
            <option value="">全部主体</option>
            <option value="WAREHOUSE">WAREHOUSE（分仓 20%）</option>
            <option value="MARKET">MARKET（市场部 5%）</option>
            <option value="HQ">HQ（总部 75%）</option>
          </select>
        </label>
        <label class="field"><span>主体编号 partyId</span><input v-model="slPartyId" placeholder="如 WH-1001 / MKT-001 / HQ-001" /></label>
        <label class="field"><span>账期起始 periodStart</span><input v-model="slPeriodStart" placeholder="yyyy-MM，如 2026-12" /></label>
        <label class="field"><span>账期截止 periodEnd</span><input v-model="slPeriodEnd" placeholder="yyyy-MM，如 2026-12" /></label>
        <label class="field"><span>分页 page / pageSize</span>
          <div class="key-row">
            <input v-model="slPage" placeholder="page=1" />
            <input v-model="slPageSize" placeholder="pageSize=20" />
          </div>
        </label>
      </div>
      <div class="quick-points">
        <span>快捷场景：</span>
        <button class="chip" @click="handleSettlementLedger('all')">全部流水</button>
        <button class="chip" @click="handleSettlementLedger('warehouse')">分仓 20%</button>
        <button class="chip" @click="handleSettlementLedger('market')">市场部 5%</button>
        <button class="chip" @click="handleSettlementLedger('hq')">总部 75%</button>
        <button class="chip" @click="handleSettlementLedger('partyId')">按主体 WH-1001</button>
        <button class="chip" @click="handleSettlementLedger('period')">按账期 2026-12</button>
        <button class="chip" @click="handleSettlementLedger('paged')">分页（pageSize=2）</button>
        <button class="chip" @click="handleSettlementLedger('noToken')">无 Token（40101）</button>
        <button class="chip" @click="handleSettlementLedger('consumer')">CONSUMER 越权（40301）</button>
        <button class="chip" @click="handleSettlementLedger('badType')">非法 partyType（40001）</button>
        <button class="chip" @click="handleSettlementLedger('badPeriod')">非法账期（40001）</button>
        <button class="chip" @click="handleSettlementLedger('reversedPeriod')">账期倒置（40001）</button>
        <button class="chip" @click="handleSettlementLedger('badPageSize')">pageSize 超限（40001）</button>
      </div>
      <div v-if="slError" class="alert error">{{ slError }}</div>
      <div v-if="slDone" class="alert success">{{ slDone }}</div>
      <p class="hint-inline">后台 / 联营商 @RequireRole(HQ)；读取 t_settlement_ledger，清分比例在下单时固化于 t_order_snapshot.split_ratio_json（20:5:75），后续调价不影响历史流水；退款回调已将冲销流水置为 ROLLBACKED。支持 partyType / partyId / periodStart / periodEnd 筛选与 page / pageSize（1–100）分页。</p>
    </section>

    <section class="card settlement-summary">
      <div class="profile-head">
        <h2>清分汇总统计 <span class="mono">GET /api/v1/settlements/summary</span></h2>
        <button class="mini" :disabled="ssLoading" @click="handleSettlementSummary()">
          {{ ssLoading ? '统计中...' : '查询汇总' }}
        </button>
      </div>
      <div class="fence-filters">
        <label class="field"><span>鉴权身份</span>
          <select v-model="ssRole">
            <option value="HQ">HQ（后台 / 财务）</option>
            <option value="CONSUMER">CONSUMER（越权验证）</option>
            <option value="">无 Token（40101）</option>
          </select>
        </label>
        <label class="field"><span>账期 period</span><input v-model="ssPeriod" placeholder="yyyy-MM，留空统计全部" /></label>
        <label class="field"><span>清分主体 partyType</span>
          <select v-model="ssPartyType">
            <option value="">全部主体</option>
            <option value="WAREHOUSE">WAREHOUSE（分仓 20%）</option>
            <option value="MARKET">MARKET（市场部 5%）</option>
            <option value="HQ">HQ（总部 75%）</option>
          </select>
        </label>
        <label class="field"><span>主体编号 partyId</span><input v-model="ssPartyId" placeholder="如 WH-1001" /></label>
        <label class="field"><span>流水状态 status</span>
          <select v-model="ssStatus">
            <option value="">全部状态</option>
            <option value="LEDGERED">LEDGERED（已记账）</option>
            <option value="SHARING">SHARING（分账中）</option>
            <option value="SHARED">SHARED（已分账）</option>
            <option value="ROLLBACKED">ROLLBACKED（已冲销）</option>
          </select>
        </label>
      </div>
      <div class="quick-points">
        <span>快捷场景：</span>
        <button class="chip" @click="handleSettlementSummary('all')">全量汇总</button>
        <button class="chip" @click="handleSettlementSummary('period')">按账期 2026-12</button>
        <button class="chip" @click="handleSettlementSummary('warehouse')">分仓 20% 汇总</button>
        <button class="chip" @click="handleSettlementSummary('ledgered')">仅有效记账</button>
        <button class="chip" @click="handleSettlementSummary('rollbacked')">仅冲销流水</button>
        <button class="chip" @click="handleSettlementSummary('partyId')">按主体 WH-1001</button>
        <button class="chip" @click="handleSettlementSummary('noMatch')">无匹配账期</button>
        <button class="chip" @click="handleSettlementSummary('noToken')">无 Token（40101）</button>
        <button class="chip" @click="handleSettlementSummary('consumer')">CONSUMER 越权（40301）</button>
        <button class="chip" @click="handleSettlementSummary('badPeriod')">非法账期（40001）</button>
        <button class="chip" @click="handleSettlementSummary('badType')">非法 partyType（40001）</button>
        <button class="chip" @click="handleSettlementSummary('badStatus')">非法 status（40001）</button>
      </div>
      <div v-if="ssError" class="alert error">{{ ssError }}</div>
      <div v-if="ssDone" class="alert success">{{ ssDone }}</div>
      <p class="hint-inline">后台 @RequireRole(HQ)；对 t_settlement_ledger 按 party_type / period 实时聚合，返回总笔数、有效记账额、冲销额、订单数与 byParty / byPeriod 两组明细，供财务对账与数据看板使用。</p>
    </section>

    <section class="card settlement-statements">
      <div class="profile-head">
        <h2>多方对账单列表 <span class="mono">GET /api/v1/settlements/statements</span></h2>
        <button class="mini" :disabled="stLoading" @click="handleSettlementStatements()">
          {{ stLoading ? '查询中...' : '查询对账单' }}
        </button>
      </div>
      <div class="fence-filters">
        <label class="field"><span>鉴权身份</span>
          <select v-model="stRole">
            <option value="HQ">HQ（后台 / 联营商）</option>
            <option value="CONSUMER">CONSUMER（越权验证）</option>
            <option value="">无 Token（40101）</option>
          </select>
        </label>
        <label class="field"><span>账期 period</span><input v-model="stPeriod" placeholder="yyyy-MM，如 2026-12" /></label>
        <label class="field"><span>主体编号 partyId</span><input v-model="stPartyId" placeholder="如 WH-1001 / MKT-001 / HQ-001" /></label>
        <label class="field"><span>分页 page / pageSize</span>
          <div class="key-row">
            <input v-model="stPage" placeholder="page=1" />
            <input v-model="stPageSize" placeholder="pageSize=20" />
          </div>
        </label>
      </div>
      <div class="quick-points">
        <span>快捷场景：</span>
        <button class="chip" @click="handleSettlementStatements('all')">全部对账单</button>
        <button class="chip" @click="handleSettlementStatements('period')">按账期 2026-12</button>
        <button class="chip" @click="handleSettlementStatements('warehouse')">按主体 WH-1001</button>
        <button class="chip" @click="handleSettlementStatements('paged')">分页（pageSize=2）</button>
        <button class="chip" @click="handleSettlementStatements('noMatch')">无匹配账期</button>
        <button class="chip" @click="handleSettlementStatements('noToken')">无 Token（40101）</button>
        <button class="chip" @click="handleSettlementStatements('consumer')">CONSUMER 越权（40301）</button>
        <button class="chip" @click="handleSettlementStatements('badPeriod')">非法账期（40001）</button>
        <button class="chip" @click="handleSettlementStatements('badPageSize')">pageSize 超限（40001）</button>
      </div>
      <div v-if="stError" class="alert error">{{ stError }}</div>
      <div v-if="stDone" class="alert success">{{ stDone }}</div>
      <p class="hint-inline">后台 / 联营商 @RequireRole(HQ)；按账期 + 清分主体（t_settlement_ledger.period / party_id）生成对账单，statementNo 稳定为 ST-{账期}-{主体}，展示订单数、流水笔数、记账额/冲销额/净额；含退款冲销的主体标记 ADJUSTED。</p>
    </section>

    <section class="card statement-export">
      <div class="profile-head">
        <h2>异步导出对账单 <span class="mono">POST /api/v1/settlements/statements/export</span></h2>
        <button class="mini" :disabled="exLoading" @click="handleStatementExport()">
          {{ exLoading ? '处理中...' : '提交导出任务' }}
        </button>
      </div>
      <div class="fence-filters">
        <label class="field"><span>鉴权身份</span>
          <select v-model="exRole">
            <option value="HQ">HQ（后台）</option>
            <option value="CONSUMER">CONSUMER（越权验证）</option>
            <option value="">无 Token（40101）</option>
          </select>
        </label>
        <label class="field"><span>账期 period（必填）</span><input v-model="exPeriod" placeholder="yyyy-MM，如 2026-12" /></label>
        <label class="field"><span>主体编号 partyId（可选）</span><input v-model="exPartyId" placeholder="如 WH-1001" /></label>
        <label class="field"><span>导出格式 format（必填）</span>
          <select v-model="exFormat">
            <option value="CSV">CSV（UTF-8 BOM）</option>
            <option value="EXCEL">EXCEL（.xlsx）</option>
            <option value="PDF">PDF（非法枚举验证）</option>
          </select>
        </label>
        <label class="field"><span>幂等键 Idempotency-Key（可选）</span><input v-model="exKey" placeholder="同键重复提交返回同一任务" /></label>
        <label class="field"><span>任务编号 taskId</span>
          <div class="key-row">
            <input v-model="exTaskId" placeholder="EXP-202612220001" />
            <button class="mini" :disabled="exLoading" @click="handleExportTaskQuery()">查询任务</button>
          </div>
        </label>
      </div>
      <div class="quick-points">
        <span>快捷场景：</span>
        <button class="chip" @click="handleStatementExport('csv')">CSV 全量导出</button>
        <button class="chip" @click="handleStatementExport('excel')">EXCEL 全量导出</button>
        <button class="chip" @click="handleStatementExport('party')">仅 WH-1001</button>
        <button class="chip" @click="handleStatementExport('idem')">幂等键提交（可重复点击）</button>
        <button class="chip" @click="handleExportTaskQuery('EXP-NOT-EXIST')">不存在任务（40401）</button>
        <button class="chip" @click="handleStatementExport('noToken')">无 Token（40101）</button>
        <button class="chip" @click="handleStatementExport('consumer')">CONSUMER 越权（40301）</button>
        <button class="chip" @click="handleStatementExport('badFormat')">非法 format（40001）</button>
        <button class="chip" @click="handleStatementExport('badPeriod')">非法 period（40001）</button>
        <button class="chip" @click="handleStatementExport('missing')">缺 period（40001）</button>
      </div>
      <div v-if="exError" class="alert error">{{ exError }}</div>
      <div v-if="exDone" class="alert success">{{ exDone }}</div>
      <div v-if="exTaskDetail && exTaskDetail.status === 'SUCCESS'" class="export-result">
        <span class="mono">{{ exTaskDetail.taskId }}</span>
        <span>文件：{{ exTaskDetail.fileName }}（{{ exTaskDetail.rowCount }} 条）</span>
        <span>通知：{{ exTaskDetail.notifyChannel }} · {{ exTaskDetail.notifyContent }}</span>
        <button class="mini" :disabled="exDownloading" @click="handleExportDownload()">
          {{ exDownloading ? '下载中...' : '下载文件' }}
        </button>
      </div>
      <p class="hint-inline">后台 @RequireRole(HQ)；提交返回 taskId + PROCESSING，后台按 t_settlement_ledger 生成 CSV（带 BOM）或原生 .xlsx（无外部依赖 OOXML）并写站内消息通知下载链接；支持 GET /export/{taskId} 轮询与 /download 鉴权下载，幂等键落 t_export_task 唯一约束。</p>
    </section>

    <section class="card v2-profit-share">
      <div class="profile-head">
        <h2>V2 电商收付通分账与回退 <span class="mono">POST /api/v2/profit-share/execute · /rollback</span></h2>
        <button class="mini" :disabled="psLoading" @click="handleProfitShare('execNormal')">
          {{ psLoading ? '处理中...' : '执行分账' }}
        </button>
      </div>
      <div class="fence-filters">
        <label class="field"><span>鉴权身份</span>
          <select v-model="psRole">
            <option value="HQ">HQ（内部定时 / 后台）</option>
            <option value="CONSUMER">CONSUMER（越权验证）</option>
            <option value="">无 Token（40101）</option>
          </select>
        </label>
        <label class="field"><span>订单号 orderNo</span><input v-model="psOrderNo" placeholder="O202612220000904" /></label>
        <label class="field"><span>退款单号 refundNo（rollback）</span><input v-model="psRefundNo" placeholder="R202612220000905" /></label>
        <label class="field"><span>幂等键 Idempotency-Key（execute 必填）</span><input v-model="psKey" placeholder="留空自动生成 UUID" /></label>
        <label class="field"><span>三方故障注入</span>
          <select v-model="psFailProvider">
            <option value="">正常</option>
            <option value="PROFIT_SHARE">PROFIT_SHARE（execute 503）</option>
            <option value="PROFIT_SHARE_ROLLBACK">PROFIT_SHARE_ROLLBACK（rollback 50002）</option>
          </select>
        </label>
        <label class="field checkbox-field"><span>延迟队列守卫</span>
          <label class="check-line"><input type="checkbox" v-model="psSkipDelay" /> X-Mock-Skip-Delay（跳过签收 24h 校验）</label>
        </label>
      </div>
      <div class="quick-points">
        <span>execute：</span>
        <button class="chip" @click="handleProfitShare('execNormal')">正常分账（跳过 24h）</button>
        <button class="chip" @click="handleProfitShare('execDue')">未到期（40901）</button>
        <button class="chip" @click="handleProfitShare('execIdem')">同键重放（幂等）</button>
        <button class="chip" @click="handleProfitShare('execFail')">三方失败（503）</button>
        <button class="chip" @click="handleProfitShare('execNoKey')">缺幂等键（40001）</button>
        <button class="chip" @click="handleProfitShare('execConsumer')">CONSUMER 越权</button>
        <button class="chip" @click="handleProfitShare('execNoToken')">无 Token</button>
      </div>
      <div class="quick-points">
        <span>rollback：</span>
        <button class="chip" @click="handleProfitShare('rbNormal')">正常回退（重复幂等）</button>
        <button class="chip" @click="handleProfitShare('rbFail')">回退三方失败（50002）</button>
        <button class="chip" @click="handleProfitShare('rbNotFound')">退款单不存在（40401）</button>
        <button class="chip" @click="handleProfitShare('rbConsumer')">CONSUMER 越权</button>
        <button class="chip" @click="handleProfitShare('rbNoToken')">无 Token</button>
      </div>
      <div v-if="psError" class="alert error">{{ psError }}</div>
      <div v-if="psDone" class="alert success">{{ psDone }}</div>
      <p class="hint-inline">内部 HQ 鉴权；execute 由延迟队列在签收 24h 后触发，按订单快照比例分给分仓 / 市场部二级商户（receivers），t_profit_share_execution 持久化幂等；rollback 按 refundNo 幂等，按快照比例追回并冲销 t_profit_share / t_settlement_ledger。联调顺序：先在「确认签收」区签收 904 生成 24h 分账排期，再执行 execute；rollback 使用 905 / R202612220000905。</p>
    </section>

    <section class="card v2-ps-callback">
      <div class="profile-head">
        <h2>V2 分账 / 回退结果回调 <span class="mono">POST /api/v2/callbacks/profit-share</span></h2>
        <button class="mini" :disabled="pscbLoading" @click="loadPscbState()">刷新探针</button>
      </div>
      <div class="fence-filters">
        <label class="field"><span>分账 / 回退单号 shareNo</span><input v-model="pscbShareNo" placeholder="留空自动取最近执行单" /></label>
        <label class="field"><span>订单号 orderNo</span><input v-model="pscbOrderNo" placeholder="留空自动取最近执行单" /></label>
        <label class="field"><span>回调结果 result</span>
          <select v-model="pscbResult">
            <option value="SUCCESS">SUCCESS</option>
            <option value="FAIL">FAIL（告警与人工处理队列）</option>
          </select>
        </label>
        <label class="field"><span>receivers（简写，参与验签）</span><input v-model="pscbReceivers" placeholder="WAREHOUSE:MCH-WH-1001:5.98,MARKET:MCH-MKT-001:1.50" /></label>
      </div>
      <div class="quick-points">
        <span>分账回调：</span>
        <button class="chip" :disabled="pscbLoading" @click="handleProfitShareCallback('success')">SUCCESS 确认分账</button>
        <button class="chip" :disabled="pscbLoading" @click="handleProfitShareCallback('fail')">FAIL 入人工队列</button>
        <button class="chip" :disabled="pscbLoading" @click="handleProfitShareCallback('amountMismatch')">金额不一致</button>
        <button class="chip" :disabled="pscbLoading" @click="handleProfitShareCallback('badSign')">验签失败</button>
        <button class="chip" :disabled="pscbLoading" @click="handleProfitShareCallback('expired')">时间窗过期</button>
        <button class="chip" :disabled="pscbLoading" @click="handleProfitShareCallback('missing')">业务单不存在</button>
        <button class="chip" :disabled="pscbLoading" @click="handleProfitShareCallback('dup')">重复回调（幂等）</button>
      </div>
      <div class="quick-points">
        <span>回退回调：</span>
        <button class="chip" :disabled="pscbLoading" @click="handleProfitShareCallback('rollbackSuccess')">RB SUCCESS 确认回退</button>
        <button class="chip" :disabled="pscbLoading" @click="handleProfitShareCallback('rollbackFail')">RB FAIL 入人工队列</button>
      </div>
      <div v-if="pscbError" class="alert error">{{ pscbError }}</div>
      <div v-if="pscbDone" class="alert success">{{ pscbDone }}</div>
      <p class="hint-inline">支付平台免鉴权，HMAC-SHA256 验签（/mock/profit-share-callback-sign，canonical 含 PROFIT_SHARE 类型前缀与接收方摘要：timestamp + PROFIT_SHARE + shareNo + orderNo + result + receiversDigest）；验签失败 / 重复 / 异常均返回固定 {code:0,message:"success"} 并落 t_callback_log，SUCCESS / FAIL 更新分账单与清分流水，失败进 t_manual_review_queue 与站内告警消息。联调顺序：先执行接口 37 的 execute 生成 PS 分账单，再发 SUCCESS/FAIL；回退回调需先完成 rollback 生成 RB 单号。</p>
      <div v-if="pscbState" class="pscb-probe">
        <div class="probe-col">
          <h3>回调日志 t_callback_log</h3>
          <div v-if="!pscbState.callbacks?.length" class="empty">暂无分账回调记录</div>
          <div v-for="c in pscbState.callbacks" :key="c.id" class="fence-item">
            <div><strong class="mono">{{ c.share_no || '—' }}</strong> · {{ c.status }} · {{ c.reason || '—' }}</div>
            <div class="chip">{{ c.callback_type }} · {{ c.result || '—' }} · {{ c.order_no || '—' }}</div>
            <div class="mono hint-inline">{{ c.idem_key || '（未占用幂等键）' }}</div>
          </div>
        </div>
        <div class="probe-col">
          <h3>告警与人工处理队列</h3>
          <div v-if="!pscbState.manualQueue?.length && !pscbState.alerts?.length" class="empty">暂无告警</div>
          <div v-for="m in pscbState.manualQueue" :key="m.queue_no" class="fence-item">
            <div><strong class="mono">{{ m.queue_no }}</strong> · {{ m.status }} · {{ m.alert_type }}</div>
            <div>{{ m.reason }}</div>
          </div>
          <div v-for="(a, i) in pscbState.alerts" :key="i" class="fence-item">
            <div><strong>{{ a.title }}</strong> · {{ a.status }}</div>
            <div class="mono hint-inline">{{ a.content }}</div>
          </div>
        </div>
        <div class="probe-col">
          <h3>分账单与清分流水</h3>
          <div v-if="!pscbState.shares?.length" class="empty">暂无分账记录</div>
          <div v-for="(s, i) in pscbState.shares" :key="i" class="fence-item">
            <div><strong class="mono">{{ s.share_no }}</strong> · {{ s.party_type }} · ¥{{ s.amount }}</div>
            <div class="chip">{{ s.status }} · 回调 {{ s.callback_status || '—' }} · {{ s.order_no }}</div>
          </div>
          <div v-for="(r, i) in pscbState.rollbacks" :key="'rb' + i" class="fence-item">
            <div><strong class="mono">{{ r.rollback_no }}</strong> · {{ r.party_type }} · ¥{{ r.amount }}</div>
            <div class="chip">回退 {{ r.status }} · {{ r.order_no }}</div>
          </div>
        </div>
      </div>
    </section>

    <section class="card admin-warehouses">
      <div class="profile-head">
        <h2>后台 · 仓库列表 <span class="mono">GET /api/v1/admin/warehouses</span></h2>
        <button class="mini" :disabled="awLoading" @click="handleAdminWarehouses()">查询仓库</button>
      </div>
      <div class="fence-filters">
        <label class="field"><span>鉴权角色</span>
          <select v-model="awRole">
            <option value="HQ">HQ（允许）</option>
            <option value="CONSUMER">CONSUMER（应 403）</option>
            <option value="WAREHOUSE">WAREHOUSE（应 403）</option>
          </select>
        </label>
        <label class="field"><span>状态 status</span>
          <select v-model="awStatus">
            <option value="">全部</option>
            <option value="ONLINE">ONLINE</option>
            <option value="OFFLINE">OFFLINE</option>
            <option value="BUSY">BUSY</option>
            <option value="AUDITING">AUDITING</option>
            <option value="UNKNOWN">UNKNOWN（非法值）</option>
          </select>
        </label>
        <label class="field"><span>行政区 district</span><input v-model="awDistrict" placeholder="如 南山 / 福田，模糊匹配围栏" /></label>
        <label class="field"><span>分页 page / pageSize</span>
          <div class="key-row">
            <input v-model.number="awPage" type="number" min="1" placeholder="page" />
            <input v-model.number="awPageSize" type="number" min="1" max="100" placeholder="pageSize" />
          </div>
        </label>
      </div>
      <div class="quick-points">
        <button class="chip" :disabled="awLoading" @click="handleAdminWarehouses('all')">全部仓库</button>
        <button class="chip" :disabled="awLoading" @click="handleAdminWarehouses('online')">仅 ONLINE</button>
        <button class="chip" :disabled="awLoading" @click="handleAdminWarehouses('busy')">仅 BUSY</button>
        <button class="chip" :disabled="awLoading" @click="handleAdminWarehouses('district')">南山区围栏</button>
        <button class="chip" :disabled="awLoading" @click="handleAdminWarehouses('invalidStatus')">非法状态 40001</button>
        <button class="chip" :disabled="awLoading" @click="handleAdminWarehouses('forbidden')">非 HQ 40301</button>
      </div>
      <div v-if="awError" class="alert error">{{ awError }}</div>
      <div v-if="awResult" class="fence-list">
        <div class="chip">共 {{ awResult.total }} 个仓库 · 当前页 {{ awResult.list.length }} 条</div>
        <div v-for="w in awResult.list" :key="w.id" class="fence-item">
          <div><strong>{{ w.name }}</strong> <span class="mono">#{{ w.id }}</span> · {{ w.status }} · 审核 {{ w.auditResult || '—' }}</div>
          <div class="hint-inline">负责人 {{ w.ownerId }} · {{ w.businessHours }} · 半径 {{ w.radius }}m · ({{ w.lng }}, {{ w.lat }})</div>
          <div class="hint-inline">{{ w.address || '—' }} · {{ w.phone || '—' }}</div>
          <div class="chip" v-if="w.districts?.length">围栏行政区：{{ w.districts.join('、') }}</div>
        </div>
      </div>
      <p class="hint-inline">后台管理首项，落在 geo 服务；仅 HQ 角色可访问，未授权返回 40301；status 仅接受 ONLINE / OFFLINE / BUSY / AUDITING，district 通过有效电子围栏关联模糊匹配；分页参数 page ≥ 1、pageSize 1–100。</p>
      <div class="fence-write">
        <h3>新建仓库 <span class="mono">POST /api/v1/admin/warehouses</span></h3>
        <div class="fence-filters">
          <label class="field"><span>仓库名称 name</span><input v-model="awCreateName" placeholder="留空自动生成" /></label>
          <label class="field"><span>负责人 ownerId</span><input v-model="awCreateOwner" /></label>
          <label class="field"><span>经度 lng</span><input v-model="awCreateLng" /></label>
          <label class="field"><span>纬度 lat</span><input v-model="awCreateLat" /></label>
          <label class="field"><span>营业时间 businessHours</span><input v-model="awCreateHours" placeholder="09:00-22:00" /></label>
          <label class="field"><span>半径 radius（米）</span><input v-model.number="awCreateRadius" type="number" min="100" max="50000" /></label>
          <label class="field"><span>电话 phone</span><input v-model="awCreatePhone" /></label>
          <label class="field"><span>地址 address</span><input v-model="awCreateAddress" /></label>
        </div>
        <div class="quick-points">
          <span>幂等键 Idempotency-Key（可选）：</span><input v-model="awCreateKey" placeholder="留空则每次自动生成" />
        </div>
        <div class="quick-points">
          <button class="chip" :disabled="awCreateLoading" @click="handleAdminWarehouseCreate()">新建仓库（AUDITING）</button>
          <button class="chip" :disabled="awCreateLoading" @click="handleAdminWarehouseCreate('idempotent')">固定幂等键重复提交</button>
          <button class="chip" :disabled="awCreateLoading" @click="handleAdminWarehouseCreate('dupName')">名称重复 40901</button>
          <button class="chip" :disabled="awCreateLoading" @click="handleAdminWarehouseCreate('badHours')">营业时间非法 40001</button>
          <button class="chip" :disabled="awCreateLoading" @click="handleAdminWarehouseCreate('badCoord')">坐标越界 40001</button>
          <button class="chip" :disabled="awCreateLoading" @click="handleAdminWarehouseCreate('forbidden')">非 HQ 40301</button>
        </div>
        <div v-if="awCreateError" class="alert error">{{ awCreateError }}</div>
        <div v-if="awCreateDone" class="alert success">{{ awCreateDone }}</div>
        <p class="hint-inline">HQ 鉴权；新建后状态为 AUDITING（待入驻审核），供后续审核接口流转；businessHours 格式 HH:mm-HH:mm 且起始早于结束，radius 100–50000，坐标按 GCJ-02 校验；传 Idempotency-Key 时重复请求返回 40903。</p>
      </div>
      <div class="fence-write">
        <h3>入驻审核 <span class="mono">PUT /api/v1/admin/warehouses/{id}/audit</span></h3>
        <div class="fence-filters">
          <label class="field"><span>仓库 ID</span><input v-model="awAuditId" placeholder="如 1004" /></label>
          <label class="field"><span>审核结果 auditResult</span>
            <select v-model="awAuditResult">
              <option value="PASS">PASS（通过 → OFFLINE 待上线）</option>
              <option value="REJECT">REJECT（驳回，可重新审核）</option>
            </select>
          </label>
          <label class="field"><span>备注 remark</span><input v-model="awAuditRemark" placeholder="审核意见" /></label>
        </div>
        <div class="quick-points">
          <button class="chip" :disabled="awAuditLoading" @click="handleAdminWarehouseAudit('createThenPass')">新建并审核通过</button>
          <button class="chip" :disabled="awAuditLoading" @click="handleAdminWarehouseAudit('pass')">PASS 审核</button>
          <button class="chip" :disabled="awAuditLoading" @click="handleAdminWarehouseAudit('reject')">REJECT 驳回</button>
          <button class="chip" :disabled="awAuditLoading" @click="handleAdminWarehouseAudit('alreadyAudited')">已营业仓库 40901</button>
          <button class="chip" :disabled="awAuditLoading" @click="handleAdminWarehouseAudit('invalidResult')">非法结果 40001</button>
          <button class="chip" :disabled="awAuditLoading" @click="handleAdminWarehouseAudit('notFound')">仓库不存在 40401</button>
          <button class="chip" :disabled="awAuditLoading" @click="handleAdminWarehouseAudit('forbidden')">非 HQ 40301</button>
        </div>
        <div v-if="awAuditError" class="alert error">{{ awAuditError }}</div>
        <div v-if="awAuditDone" class="alert success">{{ awAuditDone }}</div>
        <p class="hint-inline">仅 HQ 可审核；状态机守卫要求 warehouse.status = AUDITING 且未 PASS（否则 40901）；PASS 写入 audit_result=PASS 并转 OFFLINE（后续由营业状态接口上线），REJECT 保留 AUDITING 与备注以便补充材料后重新审核；remark 落 t_warehouse.audit_remark。</p>
      </div>
      <div class="fence-write">
        <h3>营业状态变更 <span class="mono">PUT /api/v1/admin/warehouses/{id}/status</span></h3>
        <div class="fence-filters">
          <label class="field"><span>仓库 ID</span><input v-model="awStatusId" placeholder="如 1004" /></label>
          <label class="field"><span>营业状态 status</span>
            <select v-model="awStatusValue">
              <option value="ONLINE">ONLINE</option>
              <option value="OFFLINE">OFFLINE</option>
              <option value="BUSY">BUSY</option>
              <option value="CLOSED">CLOSED（非法值）</option>
            </select>
          </label>
          <label class="field"><span>角色</span>
            <select v-model="awStatusRole">
              <option value="HQ">HQ</option>
              <option value="WAREHOUSE">WAREHOUSE（仅本仓）</option>
              <option value="CONSUMER">CONSUMER（应 403）</option>
            </select>
          </label>
          <label class="field"><span>登录用户 ID（仓角色归属校验）</span><input v-model="awStatusUserId" placeholder="如 W-001" /></label>
        </div>
        <div class="quick-points">
          <button class="chip" :disabled="awStatusLoading" @click="handleAdminWarehouseStatus('fullFlow')">新建+审核+上线</button>
          <button class="chip" :disabled="awStatusLoading" @click="handleAdminWarehouseStatus('online')">ONLINE</button>
          <button class="chip" :disabled="awStatusLoading" @click="handleAdminWarehouseStatus('busy')">BUSY</button>
          <button class="chip" :disabled="awStatusLoading" @click="handleAdminWarehouseStatus('offline')">OFFLINE</button>
          <button class="chip" :disabled="awStatusLoading" @click="handleAdminWarehouseStatus('unaudited')">未审核仓 40901</button>
          <button class="chip" :disabled="awStatusLoading" @click="handleAdminWarehouseStatus('invalidStatus')">非法状态 40001</button>
          <button class="chip" :disabled="awStatusLoading" @click="handleAdminWarehouseStatus('notFound')">不存在 40401</button>
          <button class="chip" :disabled="awStatusLoading" @click="handleAdminWarehouseStatus('ownerAllowed')">仓 W-001 改本仓</button>
          <button class="chip" :disabled="awStatusLoading" @click="handleAdminWarehouseStatus('ownerDenied')">仓改他仓 40301</button>
          <button class="chip" :disabled="awStatusLoading" @click="handleAdminWarehouseStatus('forbidden')">C 端 40301</button>
        </div>
        <div v-if="awStatusError" class="alert error">{{ awStatusError }}</div>
        <div v-if="awStatusDone" class="alert success">{{ awStatusDone }}</div>
        <p class="hint-inline">HQ / WAREHOUSE 角色；仅接受 ONLINE / OFFLINE / BUSY（40001）；须先通过入驻审核（audit_result=PASS，否则 40901）；WAREHOUSE 角色仅可操作 owner_id 与自身 userId 一致的仓库（否则 40301）；重复设为同一状态幂等成功。</p>
      </div>
    </section>

    <section class="card admin-products">
      <div class="profile-head">
        <h2>后台 · 商品库列表 <span class="mono">GET /api/v1/admin/products</span></h2>
        <button class="mini" :disabled="apLoading" @click="handleAdminProducts()">查询商品</button>
      </div>
      <div class="fence-filters">
        <label class="field"><span>鉴权角色</span>
          <select v-model="apRole">
            <option value="HQ">HQ（允许）</option>
            <option value="WAREHOUSE">WAREHOUSE（允许）</option>
            <option value="CONSUMER">CONSUMER（应 403）</option>
          </select>
        </label>
        <label class="field"><span>SPU 编码 spuId（精确）</span><input v-model="apSpuId" placeholder="如 SPU-1001" /></label>
        <label class="field"><span>货架码 shelfCode（模糊）</span><input v-model="apShelfCode" placeholder="如 A-01 / A" /></label>
        <label class="field"><span>状态 status</span>
          <select v-model="apStatus">
            <option value="">全部</option>
            <option value="ON_SALE">ON_SALE</option>
            <option value="OFF_SALE">OFF_SALE</option>
            <option value="UNKNOWN">UNKNOWN（非法值）</option>
          </select>
        </label>
        <label class="field"><span>分页 page / pageSize</span>
          <div class="key-row">
            <input v-model.number="apPage" type="number" min="1" placeholder="page" />
            <input v-model.number="apPageSize" type="number" min="1" max="100" placeholder="pageSize" />
          </div>
        </label>
      </div>
      <div class="quick-points">
        <button class="chip" :disabled="apLoading" @click="handleAdminProducts('all')">全部商品</button>
        <button class="chip" :disabled="apLoading" @click="handleAdminProducts('spu')">SPU-1001</button>
        <button class="chip" :disabled="apLoading" @click="handleAdminProducts('shelf')">货架 A-01</button>
        <button class="chip" :disabled="apLoading" @click="handleAdminProducts('shelfPrefix')">货架前缀 A</button>
        <button class="chip" :disabled="apLoading" @click="handleAdminProducts('onSale')">仅 ON_SALE</button>
        <button class="chip" :disabled="apLoading" @click="handleAdminProducts('paging')">分页 2/2</button>
        <button class="chip" :disabled="apLoading" @click="handleAdminProducts('invalidStatus')">非法状态 40001</button>
        <button class="chip" :disabled="apLoading" @click="handleAdminProducts('forbidden')">非后台角色 40301</button>
      </div>
      <div v-if="apError" class="alert error">{{ apError }}</div>
      <div v-if="apResult" class="fence-list">
        <div class="chip">共 {{ apResult.total }} 个商品 · 当前页 {{ apResult.list.length }} 条</div>
        <div v-for="p in apResult.list" :key="p.id" class="fence-item">
          <div><strong>{{ p.title }}</strong> <span class="mono">{{ p.spuId }}</span> · ¥{{ p.price }} · {{ p.status }}</div>
          <div class="hint-inline">{{ p.subtitle || '—' }} · 货架 {{ p.shelfCode || '—' }} · 分类 {{ p.categoryId || '—' }} · 排序 {{ p.sortNo }}</div>
          <div class="chip" v-if="p.skuIds?.length">SKU：{{ p.skuIds.join('、') }}</div>
          <div class="chip" v-if="p.isBundle">套装内容物 {{ p.bundleItems?.length || 0 }} 项 · 贺卡 {{ p.supportGreetingCard ? `≤${p.greetingCardLimit}字` : '不支持' }}</div>
        </div>
      </div>
      <p class="hint-inline">落在 catalog 服务；HQ / WAREHOUSE 角色（40301）；spuId 精确匹配、shelfCode 模糊匹配，附 status 筛选与分页；返回商品档案、套装内容物与关联 SKU 列表，供后续新增 / 编辑商品与上下架使用。</p>
    </section>

    <section class="card admin-product-create">
      <div class="profile-head">
        <h2>后台 · 新增商品 <span class="mono">POST /api/v1/admin/products</span></h2>
        <button class="mini" :disabled="apcLoading" @click="handleAdminProductCreate()">新增商品</button>
      </div>
      <div class="fence-filters">
        <label class="field"><span>鉴权角色</span>
          <select v-model="apcRole">
            <option value="HQ">HQ（允许）</option>
            <option value="WAREHOUSE">WAREHOUSE（应 403）</option>
          </select>
        </label>
        <label class="field"><span>商品标题 title *</span><input v-model="apcTitle" placeholder="如 新建时令鲜果礼盒" /></label>
        <label class="field"><span>售价 price *</span><input v-model="apcPrice" placeholder="如 39.90" /></label>
        <label class="field"><span>货架码 shelfCode *（A-01）</span><input v-model="apcShelfCode" placeholder="如 E-01" /></label>
        <label class="field"><span>图片 images（逗号分隔，首张作封面）</span><input v-model="apcImages" placeholder="https://cdn.example.com/p/1.jpg" /></label>
        <label class="field"><span>副标题 subtitle</span><input v-model="apcSubtitle" placeholder="选填" /></label>
        <label class="field"><span>原价 originalPrice</span><input v-model="apcOriginalPrice" placeholder="选填" /></label>
        <label class="field"><span>分类 categoryId</span><input v-model="apcCategoryId" placeholder="如 CAT-FRUIT" /></label>
        <label class="field"><span>幂等键 Idempotency-Key（选填）</span><input v-model="apcIdempotencyKey" placeholder="重复提交返回 40903" /></label>
        <label class="field"><span>套装内容物 bundleItems（JSON）</span><input v-model="apcBundleItems" placeholder='[{"name":"西瓜","qty":1}]' /></label>
        <label class="field"><span>支持贺卡</span>
          <select v-model="apcSupportCard">
            <option :value="false">不支持</option>
            <option :value="true">支持（默认 ≤20 字）</option>
          </select>
        </label>
      </div>
      <div class="quick-points">
        <button class="chip" :disabled="apcLoading" @click="handleAdminProductCreate('minimal')">最小字段创建</button>
        <button class="chip" :disabled="apcLoading" @click="handleAdminProductCreate('bundle')">套装 + 多图 + 贺卡</button>
        <button class="chip" :disabled="apcLoading" @click="handleAdminProductCreate('idempotent')">固定幂等键（再点 40903）</button>
        <button class="chip" :disabled="apcLoading" @click="handleAdminProductCreate('duplicateShelf')">货架重复 40901</button>
        <button class="chip" :disabled="apcLoading" @click="handleAdminProductCreate('badShelf')">货架非法 40001</button>
        <button class="chip" :disabled="apcLoading" @click="handleAdminProductCreate('badPrice')">价格非法 40001</button>
        <button class="chip" :disabled="apcLoading" @click="handleAdminProductCreate('badBundle')">套装非法 40001</button>
        <button class="chip" :disabled="apcLoading" @click="handleAdminProductCreate('forbidden')">非 HQ 40301</button>
      </div>
      <div v-if="apcError" class="alert error">{{ apcError }}</div>
      <div v-if="apcDone" class="alert">{{ apcDone }}</div>
      <p class="hint-inline">仅 HQ 可新增；shelfCode 格式 [A-Z]-[0-9]{2} 且不可重复（40901）；自动生成 SPU-xxxx / SKU-xxxx-01 并初始化各仓默认库存 50；bundleItems 非空时标记套装并生成 bundle_json；传 Idempotency-Key 时重复请求返回 40903。</p>
    </section>

    <section class="card admin-product-update">
      <div class="profile-head">
        <h2>后台 · 编辑商品 / 上下架 <span class="mono">PUT /api/v1/admin/products/{id}</span></h2>
        <button class="mini" :disabled="apuLoading" @click="handleAdminProductUpdate()">提交更新</button>
      </div>
      <div class="fence-filters">
        <label class="field"><span>鉴权角色</span>
          <select v-model="apuRole">
            <option value="HQ">HQ（允许）</option>
            <option value="WAREHOUSE">WAREHOUSE（应 403）</option>
          </select>
        </label>
        <label class="field"><span>商品 ID（数字或 SPU-xxxx）*</span><input v-model="apuId" placeholder="如 3001 / SPU-1001" /></label>
        <label class="field"><span>状态 status（上下架）</span>
          <select v-model="apuStatus">
            <option value="">不修改</option>
            <option value="ON_SALE">ON_SALE（上架）</option>
            <option value="OFF_SALE">OFF_SALE（下架）</option>
            <option value="UNKNOWN">UNKNOWN（非法值）</option>
          </select>
        </label>
        <label class="field"><span>商品标题 title</span><input v-model="apuTitle" placeholder="留空则不修改" /></label>
        <label class="field"><span>售价 price</span><input v-model="apuPrice" placeholder="留空则不修改" /></label>
        <label class="field"><span>货架码 shelfCode</span><input v-model="apuShelfCode" placeholder="如 F-01" /></label>
        <label class="field"><span>图片 images（首张作封面）</span><input v-model="apuImages" placeholder="留空则不修改" /></label>
        <label class="field"><span>套装内容物 bundleItems（[] 解除套装）</span><input v-model="apuBundleItems" placeholder='[{"name":"西瓜","qty":1}]' /></label>
        <label class="field"><span>支持贺卡</span>
          <select v-model="apuSupportCard">
            <option value="">不修改</option>
            <option value="true">支持</option>
            <option value="false">不支持</option>
          </select>
        </label>
      </div>
      <div class="quick-points">
        <button class="chip" :disabled="apuLoading" @click="handleAdminProductUpdate('price')">改价 39.90</button>
        <button class="chip" :disabled="apuLoading" @click="handleAdminProductUpdate('offSale')">下架 OFF_SALE</button>
        <button class="chip" :disabled="apuLoading" @click="handleAdminProductUpdate('onSale')">上架 ON_SALE</button>
        <button class="chip" :disabled="apuLoading" @click="handleAdminProductUpdate('title')">改标题</button>
        <button class="chip" :disabled="apuLoading" @click="handleAdminProductUpdate('bundleClear')">SPU 解除套装</button>
        <button class="chip" :disabled="apuLoading" @click="handleAdminProductUpdate('spuId')">SPU 编码改价</button>
        <button class="chip" :disabled="apuLoading" @click="handleAdminProductUpdate('duplicateShelf')">货架冲突 40901</button>
        <button class="chip" :disabled="apuLoading" @click="handleAdminProductUpdate('badStatus')">非法状态 40001</button>
        <button class="chip" :disabled="apuLoading" @click="handleAdminProductUpdate('notFound')">不存在 40401</button>
        <button class="chip" :disabled="apuLoading" @click="handleAdminProductUpdate('empty')">空更新 40001</button>
        <button class="chip" :disabled="apuLoading" @click="handleAdminProductUpdate('forbidden')">非 HQ 40301</button>
      </div>
      <div v-if="apuError" class="alert error">{{ apuError }}</div>
      <div v-if="apuDone" class="alert">{{ apuDone }}</div>
      <p class="hint-inline">仅 HQ 可编辑；id 支持数字主键或 SPU-xxxx；未传字段保持不变，bundleItems=[] 解除套装；改价/上下架同步 SKU，历史订单快照独立存于 trade 服务不受影响。</p>
    </section>

    <section class="card admin-orders">
      <div class="profile-head">
        <h2>后台 · 订单监控列表 <span class="mono">GET /api/v1/admin/orders</span></h2>
        <button class="mini" :disabled="aoLoading" @click="handleAdminOrders()">查询订单</button>
      </div>
      <div class="fence-filters">
        <label class="field"><span>鉴权角色</span>
          <select v-model="aoRole">
            <option value="HQ">HQ（全部订单）</option>
            <option value="WAREHOUSE">WAREHOUSE（W-001 所属仓）</option>
            <option value="CONSUMER">CONSUMER（应 403）</option>
            <option value="NONE">无 Token（应 401）</option>
          </select>
        </label>
        <label class="field"><span>订单状态 status</span>
          <select v-model="aoStatus">
            <option value="">全部状态</option>
            <option value="PENDING_PAY">PENDING_PAY</option>
            <option value="WAIT_ACCEPT">WAIT_ACCEPT</option>
            <option value="PICKING">PICKING</option>
            <option value="WAIT_PICKUP">WAIT_PICKUP</option>
            <option value="DELIVERING">DELIVERING</option>
            <option value="COMPLETED">COMPLETED</option>
            <option value="CANCELLED">CANCELLED</option>
            <option value="REFUNDING">REFUNDING</option>
            <option value="REFUNDED">REFUNDED</option>
            <option value="UNKNOWN">UNKNOWN（非法值）</option>
          </select>
        </label>
        <label class="field"><span>仓库 warehouseId</span><input v-model="aoWarehouseId" placeholder="如 1001" /></label>
        <label class="field"><span>开始时间 startTime</span><input v-model="aoStartTime" placeholder="yyyy-MM-dd HH:mm:ss" /></label>
        <label class="field"><span>结束时间 endTime</span><input v-model="aoEndTime" placeholder="yyyy-MM-dd HH:mm:ss" /></label>
        <label class="field"><span>分页</span>
          <div class="key-row"><input v-model.number="aoPage" type="number" min="1" placeholder="page" /><input v-model.number="aoPageSize" type="number" min="1" max="100" placeholder="pageSize" /></div>
        </label>
        <label class="field check-line"><input type="checkbox" v-model="aoExceptionOnly" /> 仅异常订单 exceptionOnly</label>
      </div>
      <div class="quick-points">
        <button class="chip" :disabled="aoLoading" @click="handleAdminOrders('all')">全部订单</button>
        <button class="chip" :disabled="aoLoading" @click="handleAdminOrders('waitAccept')">待接单</button>
        <button class="chip" :disabled="aoLoading" @click="handleAdminOrders('exception')">仅异常订单</button>
        <button class="chip" :disabled="aoLoading" @click="handleAdminOrders('warehouse')">1001 仓</button>
        <button class="chip" :disabled="aoLoading" @click="handleAdminOrders('timeRange')">时间区间</button>
        <button class="chip" :disabled="aoLoading" @click="handleAdminOrders('page')">分页 page=2</button>
        <button class="chip" :disabled="aoLoading" @click="handleAdminOrders('warehouseRole')">仓角色隔离</button>
        <button class="chip" :disabled="aoLoading" @click="handleAdminOrders('forbidden')">C 端越权 40301</button>
        <button class="chip" :disabled="aoLoading" @click="handleAdminOrders('noToken')">未鉴权 40101</button>
        <button class="chip" :disabled="aoLoading" @click="handleAdminOrders('badStatus')">非法状态 40001</button>
        <button class="chip" :disabled="aoLoading" @click="handleAdminOrders('badTime')">时间倒置 40001</button>
        <button class="chip" :disabled="aoLoading" @click="handleAdminOrders('badWarehouse')">非法仓库 40001</button>
      </div>
      <div v-if="aoError" class="alert error">{{ aoError }}</div>
      <div v-if="aoResult" class="fence-list">
        <div class="fence-item" v-for="item in aoResult.list" :key="item.orderNo">
          <div class="ni-head">
            <strong class="mono">{{ item.orderNo }}</strong>
            <span class="tag" :class="item.exception ? 'tag-off' : 'tag-ok'">{{ item.statusText }}<template v-if="item.exception"> · 异常</template></span>
          </div>
          <div class="ni-meta">
            <span>¥{{ item.payAmount }}</span>
            <span>仓 {{ item.warehouseId }} {{ item.warehouseName || '' }}</span>
            <span>用户 {{ item.userId }}</span>
            <span>{{ item.createdAt }}</span>
            <span v-if="item.receiver">{{ item.receiver }} {{ item.phoneMasked }}</span>
          </div>
          <div class="ni-meta" v-if="item.deliveryNo || item.refundNo || item.exceptionReason">
            <span v-if="item.deliveryNo">配送 {{ item.deliveryNo }} · {{ item.deliveryStatus }}</span>
            <span v-if="item.refundNo">退款 {{ item.refundNo }} · {{ item.refundStatus }}</span>
            <span v-if="item.exceptionReason">异常原因：{{ item.exceptionReason }}</span>
          </div>
        </div>
        <p class="hint-inline" v-if="!aoResult.list.length">当前筛选条件下无订单。</p>
        <p class="hint-inline">共 {{ aoResult.total }} 笔 · 异常 {{ aoResult.exceptionCount }} 笔 · 分页 {{ aoPage }}/{{ Math.max(1, Math.ceil(aoResult.total / aoPageSize)) }}</p>
      </div>
      <p class="hint-inline">HQ 查看全量，WAREHOUSE 仅查看 owner_id 与自身 userId 匹配的仓库；支持 status / warehouseId / startTime~endTime / exceptionOnly / 分页；异常旗标覆盖支付超时、接单超时、退款、人工队列、配送超时治理。</p>
    </section>

    <section class="card admin-intervene">
      <div class="profile-head">
        <h2>后台 · 异常订单人工干预 <span class="mono">POST /api/v1/admin/orders/{orderNo}/intervene</span></h2>
        <button class="mini" :disabled="aiLoading" @click="handleAdminOrderIntervene()">执行干预</button>
      </div>
      <div class="fence-filters">
        <label class="field"><span>鉴权角色</span>
          <select v-model="aiRole">
            <option value="HQ">HQ（允许）</option>
            <option value="WAREHOUSE">WAREHOUSE（W-001 所属仓）</option>
            <option value="CONSUMER">CONSUMER（应 403）</option>
          </select>
        </label>
        <label class="field"><span>订单号 orderNo *</span><input v-model="aiOrderNo" placeholder="如 O202612220000904" /></label>
        <label class="field"><span>干预动作 action *</span>
          <select v-model="aiAction">
            <option value="RESCHEDULE">RESCHEDULE（重新调度配送）</option>
            <option value="REFUND">REFUND（发起全额退款）</option>
            <option value="FORCE_CANCEL">FORCE_CANCEL（强制取消）</option>
            <option value="DELETE">DELETE（非法动作）</option>
          </select>
        </label>
        <label class="field"><span>干预原因 reason *</span><input v-model="aiReason" placeholder="必填，不超过 500 字" /></label>
        <label class="field"><span>Idempotency-Key（可选）</span><input v-model="aiKey" placeholder="重复请求返回 40903" /></label>
      </div>
      <div class="quick-points">
        <button class="chip" :disabled="aiLoading" @click="handleAdminOrderIntervene('reschedule')">重新调度 904</button>
        <button class="chip" :disabled="aiLoading" @click="handleAdminOrderIntervene('refund')">强制退款 904</button>
        <button class="chip" :disabled="aiLoading" @click="handleAdminOrderIntervene('forceCancel')">强制取消 901</button>
        <button class="chip" :disabled="aiLoading" @click="handleAdminOrderIntervene('warehouseRole')">仓角色操作本仓</button>
        <button class="chip" :disabled="aiLoading" @click="handleAdminOrderIntervene('warehouseForbidden')">仓角色越权 40301</button>
        <button class="chip" :disabled="aiLoading" @click="handleAdminOrderIntervene('consumer')">C 端越权 40301</button>
        <button class="chip" :disabled="aiLoading" @click="handleAdminOrderIntervene('badAction')">非法动作 40001</button>
        <button class="chip" :disabled="aiLoading" @click="handleAdminOrderIntervene('emptyReason')">空原因 40001</button>
        <button class="chip" :disabled="aiLoading" @click="handleAdminOrderIntervene('notFound')">订单不存在 40401</button>
        <button class="chip" :disabled="aiLoading" @click="handleAdminOrderIntervene('stateConflict')">状态冲突 40901</button>
        <button class="chip" :disabled="aiLoading" @click="handleAdminOrderIntervene('idem')">重复幂等键 40903</button>
      </div>
      <div v-if="aiError" class="alert error">{{ aiError }}</div>
      <div v-if="aiDone" class="alert">{{ aiDone }}</div>
      <p class="hint-inline">FORCE_CANCEL：PENDING_PAY/WAIT_ACCEPT/PICKING/WAIT_PICKUP 可取消并释放库存预占；REFUND：支付后订单发起全额退款仲裁；RESCHEDULE：PICKING/WAIT_PICKUP/DELIVERING 改派运力重发。状态日志与 t_op_log 审计同事务落库，WAREHOUSE 仅限所属仓订单。</p>
    </section>

    <section class="card admin-dashboard">
      <div class="profile-head">
        <h2>后台 · 数据看板总览（V2） <span class="mono">GET /api/v1/admin/dashboard/overview</span></h2>
        <button class="mini" :disabled="adLoading" @click="handleAdminDashboard()">刷新看板</button>
      </div>
      <div class="fence-filters">
        <label class="field"><span>鉴权角色</span>
          <select v-model="adRole">
            <option value="HQ">HQ（允许）</option>
            <option value="WAREHOUSE">WAREHOUSE（应 403）</option>
            <option value="NONE">无 Token（应 401）</option>
          </select>
        </label>
        <label class="field"><span>趋势天数 days（1–30）</span><input v-model.number="adDays" type="number" min="1" max="30" /></label>
      </div>
      <div class="quick-points">
        <button class="chip" :disabled="adLoading" @click="handleAdminDashboard('days7')">近 7 天</button>
        <button class="chip" :disabled="adLoading" @click="handleAdminDashboard('days3')">近 3 天</button>
        <button class="chip" :disabled="adLoading" @click="handleAdminDashboard('days1')">近 1 天</button>
        <button class="chip" :disabled="adLoading" @click="handleAdminDashboard('badDays')">非法天数 40001</button>
        <button class="chip" :disabled="adLoading" @click="handleAdminDashboard('forbidden')">非 HQ 40301</button>
        <button class="chip" :disabled="adLoading" @click="handleAdminDashboard('noToken')">未鉴权 40101</button>
      </div>
      <div v-if="adError" class="alert error">{{ adError }}</div>
      <div v-if="adResult" class="dash-kpis">
        <div class="dash-kpi"><span>有效订单</span><strong>{{ adResult.orderCount }}</strong></div>
        <div class="dash-kpi"><span>GMV</span><strong>¥{{ adResult.gmv }}</strong></div>
        <div class="dash-kpi"><span>平均履约时长</span><strong>{{ adResult.avgFulfillMinutes }} 分钟</strong></div>
        <div class="dash-kpi"><span>按时履约率</span><strong>{{ (adResult.onTimeRate * 100).toFixed(1) }}%</strong></div>
      </div>
      <div v-if="adResult" class="dash-split">
        <span>清分金额：仓 ¥{{ adResult.settlementAmount.warehouse }}</span>
        <span>市场 ¥{{ adResult.settlementAmount.market }}</span>
        <span>总部 ¥{{ adResult.settlementAmount.hq }}</span>
      </div>
      <div v-if="adResult" class="dash-trend">
        <div class="dash-trend-row" v-for="p in adResult.trend" :key="p.date">
          <span class="mono dash-date">{{ p.date }}</span>
          <div class="dash-bar"><i :style="{ width: (adResult.orderCount ? Math.round(p.orders / adResult.orderCount * 100) : 0) + '%' }"></i></div>
          <span class="dash-val">{{ p.orders }} 单 · ¥{{ p.gmv }}</span>
        </div>
      </div>
      <p class="hint-inline">仅 HQ 可查看；orderCount/gmv 统计排除 PENDING_PAY 与 CANCELLED 的有效订单；履约时长与按时率基于 COMPLETED 状态日志（SLA 45 分钟）；清分金额按 t_settlement_ledger 主体实时汇总，trend 为近 days 天按日聚合。</p>
    </section>

    <section class="card admin-fulfillment-report">
      <div class="profile-head">
        <h2>后台 · 履约报表（超时率 / 外呼次数 / 运力切换） <span class="mono">GET /api/v1/admin/reports/fulfillment</span></h2>
        <button class="mini" :disabled="frLoading" @click="handleFulfillmentReport()">刷新报表</button>
      </div>
      <div class="fence-filters">
        <label class="field"><span>鉴权角色</span>
          <select v-model="frRole">
            <option value="HQ">HQ（允许）</option>
            <option value="WAREHOUSE">WAREHOUSE（应 403）</option>
            <option value="NONE">无 Token（应 401）</option>
          </select>
        </label>
      </div>
      <div class="quick-points">
        <button class="chip" :disabled="frLoading" @click="handleFulfillmentReport('hq')">HQ 查看报表</button>
        <button class="chip" :disabled="frLoading" @click="handleFulfillmentReport('voiceCall')">触发外呼后刷新</button>
        <button class="chip" :disabled="frLoading" @click="handleFulfillmentReport('switchProvider')">触发运力切换后刷新</button>
        <button class="chip" :disabled="frLoading" @click="handleFulfillmentReport('forbidden')">非 HQ 40301</button>
        <button class="chip" :disabled="frLoading" @click="handleFulfillmentReport('noToken')">未鉴权 40101</button>
      </div>
      <div v-if="frDone" class="alert">{{ frDone }}</div>
      <div v-if="frError" class="alert error">{{ frError }}</div>
      <div v-if="frResult" class="dash-kpis">
        <div class="dash-kpi"><span>有效订单</span><strong>{{ frResult.totalOrders }}</strong></div>
        <div class="dash-kpi"><span>履约超时率</span><strong>{{ (frResult.timeoutRate * 100).toFixed(1) }}%</strong></div>
        <div class="dash-kpi"><span>语音外呼次数</span><strong>{{ frResult.voiceCallCount }}</strong></div>
        <div class="dash-kpi"><span>运力切换次数</span><strong>{{ frResult.providerSwitchCount }}</strong></div>
      </div>
      <div v-if="frResult" class="dash-split">
        <span>平均接单耗时：{{ frResult.avgAcceptSeconds }} 秒</span>
        <span>超时订单：{{ frResult.timeoutOrderCount }} / {{ frResult.totalOrders }}</span>
        <span>接单样本：{{ frResult.acceptSampleCount }} 笔</span>
      </div>
      <p class="hint-inline">仅 HQ 可查看；有效订单排除 PENDING_PAY/CANCELLED；超时口径含仓库接单超时（&gt;30 分钟）、配送 ETA 超时、加价/运力切换/外呼治理及已完成订单 SLA 超时（&gt;45 分钟）；外呼与切换次数取自 t_delivery_escalation_log，平均接单秒数取自状态日志 WAIT_ACCEPT → PICKING。</p>
    </section>

    <section class="card admin-audit-logs">
      <div class="profile-head">
        <h2>后台 · 操作审计日志 <span class="mono">GET /api/v1/admin/audit-logs</span></h2>
        <button class="mini" :disabled="alLoading" @click="handleAuditLogs()">刷新日志</button>
      </div>
      <div class="fence-filters">
        <label class="field"><span>鉴权角色</span>
          <select v-model="alRole">
            <option value="HQ">HQ（全量）</option>
            <option value="WAREHOUSE">WAREHOUSE（仅所属仓）</option>
            <option value="CONSUMER">CONSUMER（应 403）</option>
            <option value="NONE">无 Token（应 401）</option>
          </select>
        </label>
        <label class="field"><span>订单号（可选）</span><input v-model="alOrderNo" placeholder="如 O202612220000903" /></label>
        <label class="field"><span>页码 page</span><input v-model.number="alPage" type="number" min="1" /></label>
        <label class="field"><span>每页 pageSize（1–100）</span><input v-model.number="alPageSize" type="number" min="1" max="100" /></label>
      </div>
      <div class="quick-points">
        <button class="chip" :disabled="alLoading" @click="handleAuditLogs('hq')">HQ 全量</button>
        <button class="chip" :disabled="alLoading" @click="handleAuditLogs('page2')">分页 page2/size5</button>
        <button class="chip" :disabled="alLoading" @click="handleAuditLogs('orderNo')">按订单号筛选</button>
        <button class="chip" :disabled="alLoading" @click="handleAuditLogs('intervene')">触发人工干预后刷新</button>
        <button class="chip" :disabled="alLoading" @click="handleAuditLogs('warehouse')">仓角色隔离</button>
        <button class="chip" :disabled="alLoading" @click="handleAuditLogs('badPage')">非法分页 40001</button>
        <button class="chip" :disabled="alLoading" @click="handleAuditLogs('forbidden')">非后台角色 40301</button>
        <button class="chip" :disabled="alLoading" @click="handleAuditLogs('noToken')">未鉴权 40101</button>
      </div>
      <div v-if="alDone" class="alert">{{ alDone }}</div>
      <div v-if="alError" class="alert error">{{ alError }}</div>
      <div v-if="alResult" class="dash-split">
        <span>共 {{ alResult.total }} 条审计记录</span>
        <span>当前第 {{ alResult.page }} 页 · 每页 {{ alResult.pageSize }} 条</span>
      </div>
      <div v-if="alResult && alResult.list.length" class="audit-table-wrap">
        <table class="audit-table">
          <thead><tr><th>ID</th><th>订单号</th><th>状态流转</th><th>操作人 / 角色</th><th>动作</th><th>备注</th><th>时间</th></tr></thead>
          <tbody>
            <tr v-for="item in alResult.list" :key="item.id">
              <td class="mono">{{ item.id }}</td>
              <td class="mono">{{ item.orderNo || '-' }}</td>
              <td>{{ (item.fromStatus || '—') + ' → ' + (item.toStatus || '—') }}</td>
              <td>{{ item.operator }} <small>({{ item.operatorRole }})</small></td>
              <td>{{ item.action }}</td>
              <td>{{ item.remark || '-' }}</td>
              <td class="mono">{{ item.createdAt }}</td>
            </tr>
          </tbody>
        </table>
      </div>
      <div v-else-if="alResult" class="alert">暂无符合条件的审计记录</div>
      <p class="hint-inline">合并 t_order_status_log（状态机流转，前缀 S-）与 t_op_log（后台干预审计，前缀 O-），按时间倒序分页；HQ 查看全量，WAREHOUSE 仅查看 owner_id 与自身 userId 匹配的仓库订单；支持按 orderNo 筛选。</p>
    </section>

    <section class="card voice-call">
      <div class="profile-head">
        <h2>消息通知 · 发起语音外呼 <span class="mono">POST /api/v1/voice-calls</span></h2>
        <button class="mini" :disabled="vcLoading" @click="handleVoiceCall()">发起外呼</button>
      </div>
      <div class="fence-filters">
        <label class="field"><span>鉴权角色</span>
          <select v-model="vcRole">
            <option value="HQ">HQ（允许）</option>
            <option value="WAREHOUSE">WAREHOUSE（仅所属仓 W-001）</option>
            <option value="CONSUMER">CONSUMER（应 403）</option>
            <option value="NONE">无 Token（应 401）</option>
          </select>
        </label>
        <label class="field"><span>手机号（明文或 138****8888）</span><input v-model="vcPhone" /></label>
        <label class="field"><span>仓库 ID</span><input v-model="vcWarehouseId" /></label>
        <label class="field"><span>订单号</span><input v-model="vcOrderNo" /></label>
        <label class="field"><span>模板</span><input v-model="vcTemplate" /></label>
      </div>
      <div class="quick-points">
        <button class="chip" :disabled="vcLoading" @click="handleVoiceCall('hq901')">HQ 外呼 901</button>
        <button class="chip" :disabled="vcLoading" @click="handleVoiceCall('wh902')">仓角色脱敏号码 902</button>
        <button class="chip" :disabled="vcLoading" @click="handleVoiceCall('idem')">幂等重复 40903</button>
        <button class="chip" :disabled="vcLoading" @click="handleVoiceCall('badPhone')">非法手机号 40001</button>
        <button class="chip" :disabled="vcLoading" @click="handleVoiceCall('notFound')">订单不存在 40401</button>
        <button class="chip" :disabled="vcLoading" @click="handleVoiceCall('forbidden')">非后台角色 40301</button>
        <button class="chip" :disabled="vcLoading" @click="handleVoiceCall('noToken')">未鉴权 40101</button>
      </div>
      <div v-if="vcDone" class="alert">{{ vcDone }}</div>
      <div v-if="vcError" class="alert error">{{ vcError }}</div>
      <div v-if="vcResult" class="dash-split">
        <span>外呼单号：<b class="mono">{{ vcResult.id }}</b></span>
        <span>状态：{{ vcResult.status }}</span>
        <span>脱敏号码：{{ vcResult.phone }}</span>
        <span>时长：{{ vcResult.durationSeconds }} 秒</span>
        <span v-if="vcResult.deliveryNo">关联配送单：{{ vcResult.deliveryNo }}</span>
      </div>
      <p class="hint-inline">HQ / 所属仓 WAREHOUSE 可发起；校验手机号、仓库与订单归属，WAREHOUSE 仅限 owner_id 与自身 userId 匹配的仓库；落 t_voice_call、t_op_log 与 t_delivery_escalation_log（不重复计入履约报表外呼次数），Idempotency-Key 重复返回 40903。</p>
    </section>

    <section class="card voice-call-detail">
      <div class="profile-head">
        <h2>消息通知 · 查询语音外呼结果 <span class="mono">GET /api/v1/voice-calls/{id}</span></h2>
        <button class="mini" :disabled="vcdLoading" @click="handleVoiceCallDetail('hqById')">查询外呼结果</button>
      </div>
      <div class="fence-filters">
        <label class="field"><span>鉴权角色</span>
          <select v-model="vcdRole">
            <option value="HQ">HQ（允许）</option>
            <option value="WAREHOUSE">WAREHOUSE（仅所属仓 W-001）</option>
            <option value="CONSUMER">CONSUMER（应 403）</option>
            <option value="NONE">无 Token（应 401）</option>
          </select>
        </label>
        <label class="field"><span>外呼单号 / 数字主键</span><input v-model="vcdId" placeholder="VC-20261223151259-XXXXXX" /></label>
      </div>
      <div class="quick-points">
        <button class="chip" :disabled="vcdLoading" @click="handleVoiceCallDetail('createThenGet')">发起并查询（52 → 53）</button>
        <button class="chip" :disabled="vcdLoading" @click="handleVoiceCallDetail('hqById')">HQ 按单号查询</button>
        <button class="chip" :disabled="vcdLoading" @click="handleVoiceCallDetail('whOwn')">所属仓 W-001 查询</button>
        <button class="chip" :disabled="vcdLoading" @click="handleVoiceCallDetail('whForeign')">非所属仓 W-002 40301</button>
        <button class="chip" :disabled="vcdLoading" @click="handleVoiceCallDetail('notFound')">外呼不存在 40401</button>
        <button class="chip" :disabled="vcdLoading" @click="handleVoiceCallDetail('badId')">空单号 40001</button>
        <button class="chip" :disabled="vcdLoading" @click="handleVoiceCallDetail('forbidden')">非后台角色 40301</button>
        <button class="chip" :disabled="vcdLoading" @click="handleVoiceCallDetail('noToken')">未鉴权 40101</button>
      </div>
      <div v-if="vcdDone" class="alert">{{ vcdDone }}</div>
      <div v-if="vcdError" class="alert error">{{ vcdError }}</div>
      <div v-if="vcdResult" class="dash-split">
        <span>外呼单号：<b class="mono">{{ vcdResult.id }}</b></span>
        <span>状态：{{ vcdResult.status }}</span>
        <span>脱敏号码：{{ vcdResult.phone }}</span>
        <span>时长：{{ vcdResult.durationSeconds }} 秒</span>
        <span>外呼结果：{{ vcdResult.callResult }}</span>
        <span>模板：{{ vcdResult.template }}</span>
        <span>外呼时间：{{ vcdResult.callAt }}</span>
        <span v-if="vcdResult.deliveryNo">关联配送单：{{ vcdResult.deliveryNo }}</span>
      </div>
      <p class="hint-inline">读取 t_voice_call 真实外呼记录，支持 VC-... 外呼单号或数字主键；返回状态、脱敏号码、时长、外呼结果、模板与关联配送单，字段与 POST /api/v1/voice-calls 一致。HQ 可查全量，WAREHOUSE 仅可查 owner_id 与自身 userId 匹配仓库的外呼；不存在 40401。</p>
    </section>

    <section class="card notification">
      <div class="profile-head">
        <h2>消息通知 · 站内信 / 模板消息推送 <span class="mono">POST /api/v1/notifications</span></h2>
        <button class="mini" :disabled="ntLoading" @click="handleNotification()">推送消息</button>
      </div>
      <div class="fence-filters">
        <label class="field"><span>鉴权角色</span>
          <select v-model="ntRole">
            <option value="HQ">HQ（允许）</option>
            <option value="WAREHOUSE">WAREHOUSE（仅自身 W-001）</option>
            <option value="CONSUMER">CONSUMER（应 403）</option>
            <option value="NONE">无 Token（应 401）</option>
          </select>
        </label>
        <label class="field"><span>目标 userId</span><input v-model="ntUserId" /></label>
        <label class="field"><span>模板</span><input v-model="ntTemplate" /></label>
        <label class="field"><span>渠道</span>
          <select v-model="ntChannel">
            <option value="IN_APP">IN_APP</option>
            <option value="TEMPLATE_MSG">TEMPLATE_MSG</option>
          </select>
        </label>
        <label class="field"><span>模板参数（JSON 对象）</span><input v-model="ntParams" /></label>
      </div>
      <div class="quick-points">
        <button class="chip" :disabled="ntLoading" @click="handleNotification('hqOrder')">HQ 配送通知</button>
        <button class="chip" :disabled="ntLoading" @click="handleNotification('custom')">自定义标题/内容</button>
        <button class="chip" :disabled="ntLoading" @click="handleNotification('system')">模板消息 SYSTEM_NOTICE</button>
        <button class="chip" :disabled="ntLoading" @click="handleNotification('whSelf')">仓角色发给自己</button>
        <button class="chip" :disabled="ntLoading" @click="handleNotification('whForbidden')">仓角色越权 40301</button>
        <button class="chip" :disabled="ntLoading" @click="handleNotification('missing')">缺 userId 40001</button>
        <button class="chip" :disabled="ntLoading" @click="handleNotification('badChannel')">非法渠道 40001</button>
        <button class="chip" :disabled="ntLoading" @click="handleNotification('idem')">幂等重复 40903</button>
        <button class="chip" :disabled="ntLoading" @click="handleNotification('forbidden')">非后台角色 40301</button>
        <button class="chip" :disabled="ntLoading" @click="handleNotification('noToken')">未鉴权 40101</button>
      </div>
      <div v-if="ntDone" class="alert">{{ ntDone }}</div>
      <div v-if="ntError" class="alert error">{{ ntError }}</div>
      <div v-if="ntResult" class="dash-split">
        <span>消息 ID：<b class="mono">{{ ntResult.messageId }}</b></span>
        <span>状态：{{ ntResult.status }}</span>
        <span>目标用户：{{ ntResult.userId }}</span>
        <span>渠道：{{ ntResult.channel }}</span>
        <span>模板：{{ ntResult.template }}</span>
        <span>标题：{{ ntResult.title }}</span>
        <span>内容：{{ ntResult.content }}</span>
      </div>
      <p class="hint-inline">仅 HQ / WAREHOUSE 可推送，WAREHOUSE 限发往自身 userId；内置 7 个模板并支持 ${orderNo}/${amount}/${content} 占位符与 title/content 覆盖；落 t_notification 与 t_op_log 审计（接口 51 可见 NOTIFICATION 记录），Idempotency-Key 重复返回 40903。</p>
    </section>

    <section class="card profile" v-if="result">
      <div class="profile-head">
        <h2>当前用户档案 <span class="mono">GET /api/v1/users/me</span></h2>
        <button class="mini" :disabled="loadingProfile" @click="loadProfile()">
          {{ loadingProfile ? '加载中...' : '刷新档案' }}
        </button>
      </div>
      <div v-if="profileError" class="alert error">{{ profileError }}</div>
      <div v-if="profile" class="kv">
        <span class="k">userId</span><span class="v mono">{{ profile.userId }}</span>
        <span class="k">nickname</span><span class="v">{{ profile.nickname }}</span>
        <span class="k">openidMasked</span><span class="v mono">{{ profile.openidMasked }}</span>
        <span class="k">referrerId</span><span class="v mono">{{ profile.referrerId || '（未绑定）' }}</span>
        <span class="k">bindTime</span><span class="v mono">{{ profile.bindTime || '—' }}</span>
      </div>
      <div v-if="!profile && !profileError" class="empty">加载档案中...</div>
    </section>

    <section class="card bind" v-if="result">
      <div class="profile-head">
        <h2>静默绑定归因 <span class="mono">POST /api/v1/referral/bind</span></h2>
      </div>
      <div class="bind-form">
        <label class="field">
          <span>referrerId <em>必填</em></span>
          <input v-model="bindReferrerId" placeholder="太阳码推广码，如 WH-003" />
        </label>
        <label class="field">
          <span>source <em>可选</em></span>
          <select v-model="bindSource">
            <option value="SOLAR_CODE">SOLAR_CODE</option>
            <option value="POSTER">POSTER</option>
            <option value="SHARE">SHARE</option>
          </select>
        </label>
      </div>
      <button class="btn" :disabled="binding || !bindReferrerId.trim()" @click="handleBind">
        {{ binding ? '绑定中...' : '发起绑定' }}
      </button>
      <div class="hint">首次绑定终身有效；重复绑定（含不同 referrerId）返回原关系，不覆盖、不报错</div>
      <div v-if="bindError" class="alert error">{{ bindError }}</div>
      <div v-if="bindResult" class="alert success">
        {{ bindResult.firstBind ? '首次绑定成功' : '已绑定，按幂等返回原关系（未覆盖）' }}
      </div>
      <div v-if="bindResult" class="kv">
        <span class="k">bound</span><span class="v mono">{{ bindResult.bound }}</span>
        <span class="k">firstBind</span><span class="v mono">{{ bindResult.firstBind }}</span>
        <span class="k">referrerId</span><span class="v mono">{{ bindResult.referrerId }}</span>
        <span class="k">bindTime</span><span class="v mono">{{ bindResult.bindTime }}</span>
      </div>
    </section>

    <section class="card poster" v-if="result">
      <div class="profile-head">
        <h2>分享海报 <span class="mono">POST /api/v1/referral/poster</span></h2>
      </div>
      <div class="bind-form">
        <label class="field">
          <span>scene <em>必填</em></span>
          <select v-model="posterScene">
            <option value="HOME">HOME · 通用海报</option>
            <option value="PRODUCT">PRODUCT · 商品海报</option>
            <option value="GIFT">GIFT · 礼赠海报</option>
          </select>
        </label>
        <label class="field">
          <span>productId <em>可选</em></span>
          <input v-model="posterProductId" placeholder="商品海报可填，如 SPU-1001" />
        </label>
      </div>
      <button class="btn" :disabled="generatingPoster || !posterScene" @click="handleGeneratePoster">
        {{ generatingPoster ? '合成中...' : '生成海报' }}
      </button>
      <div class="hint">服务端合成 PNG，二维码指向当前用户推广码，扫码即绑定归因关系</div>
      <div v-if="posterError" class="alert error">{{ posterError }}</div>
      <template v-if="posterResult">
        <div class="alert success">海报已合成</div>
        <div class="kv">
          <span class="k">qrScene</span><span class="v mono">{{ posterResult.qrScene }}</span>
          <span class="k">posterUrl</span><span class="v mono"><a :href="posterResult.posterUrl" target="_blank" rel="noopener">{{ posterResult.posterUrl }}</a></span>
          <span class="k">推广链接</span><span class="v mono"><a :href="posterResult.shareUrl">{{ posterResult.shareUrl }}</a></span>
        </div>
        <div class="poster-preview">
          <img :src="posterResult.posterUrl" alt="分享海报" />
        </div>
      </template>
    </section>

    <section class="card geo" v-if="result">
      <div class="profile-head">
        <h2>经纬度逆地址解析 <span class="mono">GET /api/v1/geo/reverse</span></h2>
        <span class="service-tag">位置与选仓域 · 8082</span>
      </div>
      <div class="bind-form">
        <label class="field">
          <span>lng <em>必填 · GCJ-02</em></span>
          <input v-model="geoLng" placeholder="113.95" />
        </label>
        <label class="field">
          <span>lat <em>必填 · GCJ-02</em></span>
          <input v-model="geoLat" placeholder="22.54" />
        </label>
      </div>
      <div class="quick-points">
        <span>快捷坐标：</span>
        <button class="chip" @click="pickPoint(113.95, 22.54)">南山科技园</button>
        <button class="chip" @click="pickPoint(114.06, 22.55)">福田中心</button>
        <button class="chip" @click="pickPoint(114.13, 22.548)">罗湖东门</button>
      </div>
      <button class="btn" :disabled="geoLoading" @click="handleReverseGeo">
        {{ geoLoading ? '解析中...' : '解析地址' }}
      </button>
      <div v-if="geoError" class="alert error">{{ geoError }}</div>
      <div v-if="geoResult" class="alert success">解析成功 · {{ geoResult.district }}</div>
      <div v-if="geoResult" class="kv">
        <span class="k">district</span><span class="v">{{ geoResult.district }}</span>
        <span class="k">address</span><span class="v">{{ geoResult.address }}</span>
        <span class="k">location</span><span class="v mono">{{ geoResult.location.lng }}, {{ geoResult.location.lat }}</span>
      </div>
    </section>

    <section class="card route" v-if="result">
      <div class="profile-head">
        <h2>核心选仓 <span class="mono">GET /api/v1/warehouses/route</span></h2>
        <span class="service-tag">围栏 + 营业中 + 库存</span>
      </div>
      <div class="hint">复用上方坐标：lng {{ geoLng || '—' }} · lat {{ geoLat || '—' }}</div>
      <label class="field" style="margin-top:12px">
        <span>skuIds <em>必填 · 逗号分隔</em></span>
        <input v-model="routeSkuIds" placeholder="SKU-1001-01,SKU-1002-01" />
      </label>
      <div class="quick-points">
        <span>测试场景：</span>
        <button class="chip" @click="pickRouteScene(113.95, 22.54, 'SKU-1001-01,SKU-1002-01')">南山全品类</button>
        <button class="chip" @click="pickRouteScene(114.06, 22.55, 'SKU-1001-01,SKU-1003-01')">福田可用</button>
        <button class="chip" @click="pickRouteScene(114.13, 22.548, 'SKU-1004-01')">罗湖 BUSY</button>
        <button class="chip" @click="pickRouteScene(113.95, 22.54, 'SKU-9999-99')">库存不足</button>
        <button class="chip" @click="pickRouteScene(113.90, 22.54, 'SKU-1001-01')">围栏外</button>
      </div>
      <button class="btn" :disabled="routeLoading" @click="handleRoute">
        {{ routeLoading ? '选仓中...' : '执行选仓' }}
      </button>
      <div v-if="routeError" class="alert error">
        {{ routeError.includes('40401') ? '40401 · 暂不在服务范围（无匹配仓库）' : routeError }}
      </div>
      <template v-if="routeResult">
        <div class="alert success">最优仓 · {{ routeResult.warehouseName }}（{{ routeResult.warehouseId }}）</div>
        <div class="kv">
          <span class="k">warehouseId</span><span class="v mono">{{ routeResult.warehouseId }}</span>
          <span class="k">warehouseName</span><span class="v">{{ routeResult.warehouseName }}</span>
          <span class="k">distanceKm</span><span class="v mono">{{ routeResult.distanceKm }}</span>
          <span class="k">etaMinutes</span><span class="v mono">{{ routeResult.etaMinutes }}（{{ routeResult.etaText }}）</span>
          <span class="k">supportedSkus</span><span class="v mono">{{ routeResult.supportedSkus.join(', ') }}</span>
          <span class="k">deliveryFee</span><span class="v mono">¥{{ routeResult.deliveryFee }}</span>
          <span class="k">freeThreshold</span><span class="v mono">¥{{ routeResult.freeDeliveryThreshold }}</span>
        </div>
      </template>
    </section>

    <section class="card nearby" v-if="result">
      <div class="profile-head">
        <h2>附近仓库 <span class="mono">GET /api/v1/warehouses/nearby</span></h2>
        <span class="service-tag">含营业状态 · 定位栏切换</span>
      </div>
      <div class="hint">复用上方坐标：lng {{ geoLng || '—' }} · lat {{ geoLat || '—' }}</div>
      <label class="field" style="margin-top:12px">
        <span>radius <em>米 · 默认 3000</em></span>
        <input v-model="nearbyRadius" placeholder="3000" />
      </label>
      <div class="quick-points">
        <span>测试场景：</span>
        <button class="chip" @click="pickNearbyScene(113.95, 22.54, '3000')">南山 3km</button>
        <button class="chip" @click="pickNearbyScene(113.95, 22.54, '25000')">全市 25km（含 BUSY）</button>
        <button class="chip" @click="pickNearbyScene(114.13, 22.548, '3000')">罗湖 BUSY</button>
        <button class="chip" @click="pickNearbyScene(113.80, 22.40, '3000')">无仓区域</button>
      </div>
      <button class="btn" :disabled="nearbyLoading" @click="handleNearby">
        {{ nearbyLoading ? '查询中...' : '查询附近仓库' }}
      </button>
      <div v-if="nearbyError" class="alert error">{{ nearbyError }}</div>
      <template v-if="nearbyResult">
        <div class="alert" :class="nearbyResult.total ? 'success' : ''">
          共 {{ nearbyResult.total }} 个仓库
        </div>
        <div v-if="!nearbyResult.total" class="empty">附近暂无仓库</div>
        <div v-else class="nearby-list">
          <div v-for="w in nearbyResult.list" :key="w.warehouseId" class="nearby-item">
            <div class="ni-head">
              <strong>{{ w.name }}</strong>
              <span class="ni-id mono">{{ w.warehouseId }}</span>
            </div>
            <div class="ni-meta">
              <span class="tag" :class="w.available ? 'tag-ok' : 'tag-off'">
                {{ w.available ? '可下单' : (w.status === 'BUSY' ? '繁忙' : (w.isOpen ? '暂不可下单' : '休息中')) }}
              </span>
              <span class="mono">{{ w.distanceKm }} km</span>
              <span class="mono">{{ w.status }}</span>
              <span class="mono">{{ w.businessHours }}</span>
            </div>
            <div class="ni-addr">{{ w.address }} · {{ w.district || '—' }}</div>
          </div>
        </div>
      </template>
    </section>

    <section class="card fence" v-if="result">
      <div class="profile-head">
        <h2>电子围栏列表 <span class="mono">GET /api/v1/fences</span></h2>
        <span class="service-tag">后台 · HQ</span>
      </div>
      <div class="hint">独立后台身份，不影响上方 C 端 token。当前身份：<strong>{{ adminRole || '未获取（将使用 C 端 token）' }}</strong></div>
      <div class="quick-points">
        <span>调试身份：</span>
        <button class="chip" :disabled="adminLoading" @click="handleMockToken('HQ')">获取 HQ 身份</button>
        <button class="chip" :disabled="adminLoading" @click="handleMockToken('CONSUMER')">切换 CONSUMER（验 40301）</button>
      </div>
      <div v-if="adminError" class="alert error">{{ adminError }}</div>
      <div class="fence-filters">
        <label class="field"><span>warehouseId <em>可选</em></span><input v-model="fenceWarehouseId" placeholder="1001" /></label>
        <label class="field"><span>district <em>可选 · 模糊</em></span><input v-model="fenceDistrict" placeholder="南山" /></label>
        <label class="field"><span>page</span><input v-model.number="fencePage" placeholder="1" /></label>
        <label class="field"><span>pageSize</span><input v-model.number="fencePageSize" placeholder="20" /></label>
      </div>
      <div class="quick-points">
        <span>快捷筛选：</span>
        <button class="chip" @click="fenceWarehouseId=''; fenceDistrict=''; fencePage=1">全部</button>
        <button class="chip" @click="fenceWarehouseId='1001'; fenceDistrict=''; fencePage=1">仓库 1001</button>
        <button class="chip" @click="fenceWarehouseId=''; fenceDistrict='南山'; fencePage=1">南山区</button>
      </div>
      <button class="btn" :disabled="fenceLoading" @click="handleFences">
        {{ fenceLoading ? '查询中...' : '查询围栏' }}
      </button>
      <div v-if="fenceError" class="alert error">
        {{ fenceError.includes('40301') ? '40301 · 当前角色无权访问（需 HQ）' : fenceError }}
      </div>
      <template v-if="fenceResult">
        <div class="alert success">共 {{ fenceResult.total }} 条围栏 · 当前页 {{ fenceResult.list.length }} 条</div>
        <div v-if="!fenceResult.list.length" class="empty">无匹配围栏</div>
        <div v-else class="fence-list">
          <div v-for="f in fenceResult.list" :key="f.id" class="fence-item">
            <div class="ni-head">
              <strong>{{ f.id }} · {{ f.district }}</strong>
              <span class="tag" :class="f.enabled ? 'tag-ok' : 'tag-off'">{{ f.enabled ? '启用' : '停用' }}</span>
            </div>
            <div class="ni-meta">
              <span class="mono">warehouseId={{ f.warehouseId }}</span>
              <span class="mono">version={{ f.version }}</span>
              <span class="mono">{{ f.polygon.length }} 个顶点</span>
            </div>
            <div class="ni-addr mono">{{ f.polygon.map(p => '[' + p.join(', ') + ']').join(' → ') }}</div>
            <button class="chip" @click="fillFenceForm(f)">填入下方表单</button>
          </div>
        </div>
      </template>

      <div class="fence-write">
        <h3>围栏写操作 <span class="mono">POST /api/v1/fences · PUT/DELETE /api/v1/fences/{id}</span></h3>
        <div class="fence-filters">
          <label class="field"><span>id <em>PUT/DELETE 必填</em></span><input v-model="fenceForm.id" placeholder="2001" /></label>
          <label class="field"><span>warehouseId</span><input v-model="fenceForm.warehouseId" placeholder="1001" /></label>
          <label class="field"><span>district</span><input v-model="fenceForm.district" placeholder="南山区" /></label>
          <label class="field"><span>version <em>PUT 乐观锁可选</em></span><input v-model="fenceForm.version" placeholder="留空不校验" /></label>
        </div>
        <label class="field"><span>polygon（GCJ-02 闭合多边形，至少 3 点）</span>
          <textarea v-model="fenceForm.polygon" rows="2" class="mono"></textarea>
        </label>
        <div class="quick-points">
          <span>enabled：</span>
          <button class="chip" :class="{ active: fenceForm.enabled }" @click="fenceForm.enabled = true">true</button>
          <button class="chip" :class="{ active: !fenceForm.enabled }" @click="fenceForm.enabled = false">false</button>
          <span class="hint-inline">场景：新建 2004 / 改 version 冲突 40901 / 删除 2002 命中在途订单 40901</span>
        </div>
        <div class="quick-points">
          <button class="btn" :disabled="!!fenceWriteLoading" @click="handleFenceWrite('POST')">
            {{ fenceWriteLoading === 'POST' ? '提交中...' : '新建围栏 POST' }}
          </button>
          <button class="btn" :disabled="!!fenceWriteLoading" @click="handleFenceWrite('PUT')">
            {{ fenceWriteLoading === 'PUT' ? '提交中...' : '编辑围栏 PUT' }}
          </button>
          <button class="btn danger" :disabled="!!fenceWriteLoading" @click="handleFenceWrite('DELETE')">
            {{ fenceWriteLoading === 'DELETE' ? '提交中...' : '逻辑删除 DELETE' }}
          </button>
        </div>
        <div v-if="fenceWriteError" class="alert error">{{ fenceWriteError }}</div>
      </div>
    </section>

    <section class="card raw" v-if="raw || refreshRaw || profileRaw || bindRaw || posterRaw || geoRaw || routeRaw || nearbyRaw || fenceRaw || fenceWriteRaw || bannerRaw || productRaw || detailRaw || stockRaw || topupRaw || cardRaw || precheckRaw || orderRaw || orderListRaw || orderDetailRaw || payRaw || cancelRaw || refundRaw || receiptRaw || statusLogRaw || callbackRaw || refundCallbackRaw || deliveryRaw || trackRaw || tipRaw || escRaw || dcRaw || slRaw || ssRaw || stRaw || exRaw || psRaw">
      <h2>原始响应</h2>
      <div class="raw-label" v-if="raw">登录 · POST /api/v1/auth/wx-login</div>
      <pre class="mono" v-if="raw">{{ raw }}</pre>
      <div class="raw-label second" v-if="refreshRaw">刷新 · POST /api/v1/auth/refresh</div>
      <pre class="mono" v-if="refreshRaw">{{ refreshRaw }}</pre>
      <div class="raw-label second" v-if="profileRaw">档案 · GET /api/v1/users/me</div>
      <pre class="mono" v-if="profileRaw">{{ profileRaw }}</pre>
      <div class="raw-label second" v-if="bindRaw">绑定 · POST /api/v1/referral/bind</div>
      <pre class="mono" v-if="bindRaw">{{ bindRaw }}</pre>
      <div class="raw-label second" v-if="posterRaw">海报 · POST /api/v1/referral/poster</div>
      <pre class="mono" v-if="posterRaw">{{ posterRaw }}</pre>
      <div class="raw-label second" v-if="geoRaw">逆地址 · GET /api/v1/geo/reverse</div>
      <pre class="mono" v-if="geoRaw">{{ geoRaw }}</pre>
      <div class="raw-label second" v-if="routeRaw">选仓 · GET /api/v1/warehouses/route</div>
      <pre class="mono" v-if="routeRaw">{{ routeRaw }}</pre>
      <div class="raw-label second" v-if="nearbyRaw">附近仓库 · GET /api/v1/warehouses/nearby</div>
      <pre class="mono" v-if="nearbyRaw">{{ nearbyRaw }}</pre>
      <div class="raw-label second" v-if="fenceRaw">电子围栏 · GET /api/v1/fences</div>
      <pre class="mono" v-if="fenceRaw">{{ fenceRaw }}</pre>
      <div class="raw-label second" v-if="fenceWriteRaw">围栏写操作 · POST/PUT/DELETE /api/v1/fences</div>
      <pre class="mono" v-if="fenceWriteRaw">{{ fenceWriteRaw }}</pre>
      <div class="raw-label second" v-if="bannerRaw">首屏 Banner · GET /api/v1/banners</div>
      <pre class="mono" v-if="bannerRaw">{{ bannerRaw }}</pre>
      <div class="raw-label second" v-if="productRaw">商品列表 · GET /api/v1/products</div>
      <pre class="mono" v-if="productRaw">{{ productRaw }}</pre>
      <div class="raw-label second" v-if="detailRaw">商品详情 · GET /api/v1/products/{id}</div>
      <pre class="mono" v-if="detailRaw">{{ detailRaw }}</pre>
      <div class="raw-label second" v-if="stockRaw">实时库存 · GET /api/v1/products/{id}/stock</div>
      <pre class="mono" v-if="stockRaw">{{ stockRaw }}</pre>
      <div class="raw-label second" v-if="topupRaw">智能凑单 · POST /api/v1/cart/topup-suggest</div>
      <pre class="mono" v-if="topupRaw">{{ topupRaw }}</pre>
      <div class="raw-label second" v-if="cardRaw">手写贺卡 · POST /api/v1/greeting-cards</div>
      <pre class="mono" v-if="cardRaw">{{ cardRaw }}</pre>
      <div class="raw-label second" v-if="precheckRaw">下单预校验 · POST /api/v1/orders/precheck</div>
      <pre class="mono" v-if="precheckRaw">{{ precheckRaw }}</pre>
      <div class="raw-label second" v-if="orderRaw">核心下单 · POST /api/v1/orders</div>
      <pre class="mono" v-if="orderRaw">{{ orderRaw }}</pre>
      <div class="raw-label second" v-if="orderListRaw">订单列表 · GET /api/v1/orders</div>
      <pre class="mono" v-if="orderListRaw">{{ orderListRaw }}</pre>
      <div class="raw-label second" v-if="orderDetailRaw">订单详情 · GET /api/v1/orders/{orderNo}</div>
      <pre class="mono" v-if="orderDetailRaw">{{ orderDetailRaw }}</pre>
      <div class="raw-label second" v-if="payRaw">发起支付 · POST /api/v1/orders/{orderNo}/pay</div>
      <pre class="mono" v-if="payRaw">{{ payRaw }}</pre>
      <div class="raw-label second" v-if="cancelRaw">取消订单 · POST /api/v1/orders/{orderNo}/cancel</div>
      <pre class="mono" v-if="cancelRaw">{{ cancelRaw }}</pre>
      <div class="raw-label second" v-if="refundRaw">申请退款 · POST /api/v1/orders/{orderNo}/refund</div>
      <pre class="mono" v-if="refundRaw">{{ refundRaw }}</pre>
      <div class="raw-label second" v-if="receiptRaw">确认签收 · POST /api/v1/orders/{orderNo}/confirm-receipt</div>
      <pre class="mono" v-if="receiptRaw">{{ receiptRaw }}</pre>
      <div class="raw-label second" v-if="statusLogRaw">状态机流转日志 · GET /api/v1/orders/{orderNo}/status-log</div>
      <pre class="mono" v-if="statusLogRaw">{{ statusLogRaw }}</pre>
      <div class="raw-label second" v-if="callbackRaw">支付回调 · POST /api/v1/callbacks/payment（含订单详情与状态日志）</div>
      <pre class="mono" v-if="callbackRaw">{{ callbackRaw }}</pre>
      <div class="raw-label second" v-if="refundCallbackRaw">退款回调 · POST /api/v1/callbacks/refund（含订单详情与状态日志）</div>
      <pre class="mono" v-if="refundCallbackRaw">{{ refundCallbackRaw }}</pre>
      <div class="raw-label second" v-if="deliveryRaw">创建配送单 · POST /api/v1/deliveries</div>
      <pre class="mono" v-if="deliveryRaw">{{ deliveryRaw }}</pre>
      <div class="raw-label second" v-if="trackRaw">实时轨迹 · GET /api/v1/deliveries/{deliveryNo}/track</div>
      <pre class="mono" v-if="trackRaw">{{ trackRaw }}</pre>
      <div class="raw-label second" v-if="tipRaw">超时自动加价 · POST /api/v1/deliveries/{deliveryNo}/tip</div>
      <pre class="mono" v-if="tipRaw">{{ tipRaw }}</pre>
      <div class="raw-label second" v-if="escRaw">超时治理 · POST /api/v1/deliveries/{deliveryNo}/escalate</div>
      <pre class="mono" v-if="escRaw">{{ escRaw }}</pre>
      <div class="raw-label second" v-if="dcRaw">配送状态与轨迹回调 · POST /api/v1/callbacks/delivery</div>
      <pre class="mono" v-if="dcRaw">{{ dcRaw }}</pre>
      <div class="raw-label second" v-if="slRaw">清分流水明细 · GET /api/v1/settlements/ledger</div>
      <pre class="mono" v-if="slRaw">{{ slRaw }}</pre>
      <div class="raw-label second" v-if="ssRaw">清分汇总统计 · GET /api/v1/settlements/summary</div>
      <pre class="mono" v-if="ssRaw">{{ ssRaw }}</pre>
      <div class="raw-label second" v-if="stRaw">多方对账单列表 · GET /api/v1/settlements/statements</div>
      <pre class="mono" v-if="stRaw">{{ stRaw }}</pre>
      <div class="raw-label second" v-if="exRaw">异步导出对账单 · POST /api/v1/settlements/statements/export</div>
      <pre class="mono" v-if="exRaw">{{ exRaw }}</pre>
      <div class="raw-label second" v-if="psRaw">V2 分账 / 回退 · POST /api/v2/profit-share/*</div>
      <pre class="mono" v-if="psRaw">{{ psRaw }}</pre>
      <div class="raw-label second" v-if="apuRaw">后台编辑商品 · PUT /api/v1/admin/products/{id}</div>
      <pre class="mono" v-if="apuRaw">{{ apuRaw }}</pre>
      <div class="raw-label second" v-if="aoRaw">后台订单监控列表 · GET /api/v1/admin/orders</div>
      <pre class="mono" v-if="aoRaw">{{ aoRaw }}</pre>
      <div class="raw-label second" v-if="aiRaw">异常订单人工干预 · POST /api/v1/admin/orders/{orderNo}/intervene</div>
      <pre class="mono" v-if="aiRaw">{{ aiRaw }}</pre>
      <div class="raw-label second" v-if="adRaw">数据看板总览 · GET /api/v1/admin/dashboard/overview</div>
      <pre class="mono" v-if="adRaw">{{ adRaw }}</pre>
      <div class="raw-label second" v-if="frRaw">履约报表 · GET /api/v1/admin/reports/fulfillment</div>
      <pre class="mono" v-if="frRaw">{{ frRaw }}</pre>
      <div class="raw-label second" v-if="alRaw">操作审计日志 · GET /api/v1/admin/audit-logs</div>
      <pre class="mono" v-if="alRaw">{{ alRaw }}</pre>
      <div class="raw-label second" v-if="vcRaw">发起语音外呼 · POST /api/v1/voice-calls</div>
      <pre class="mono" v-if="vcRaw">{{ vcRaw }}</pre>
      <div class="raw-label second" v-if="vcdRaw">查询外呼结果 · GET /api/v1/voice-calls/{id}</div>
      <pre class="mono" v-if="vcdRaw">{{ vcdRaw }}</pre>
      <div class="raw-label second" v-if="ntRaw">站内信 / 模板消息推送 · POST /api/v1/notifications</div>
      <pre class="mono" v-if="ntRaw">{{ ntRaw }}</pre>
    </section>

    <footer>同城闪送 O2O · 接口文档 v1.0 · 当前开发至第 54 个接口</footer>
  </div>
</template>

<style scoped>
:root { --brand:#0e9f6e; --brand-d:#0b7d57; --ink:#1b2430; --sub:#5b6775; --line:#e3ece7; }
* { box-sizing: border-box; }
body { margin:0; }
.page { max-width:1040px; margin:0 auto; padding:28px 20px 40px; font-family:"Microsoft YaHei","PingFang SC",sans-serif; color:var(--ink); }
.mono { font-family:Consolas,Monaco,monospace; }
.hero { background:linear-gradient(135deg,#12b981,#0e9f6e 55%,#0a7752); color:#fff; border-radius:14px; padding:30px 34px; }
.badge { display:inline-block; border:1px solid rgba(255,255,255,.5); border-radius:20px; padding:3px 14px; font-size:11px; letter-spacing:2px; margin-bottom:12px; }
.hero h1 { font-size:26px; margin:0 0 6px; }
.hero h1 .mono { font-size:16px; opacity:.8; font-weight:400; }
.hero p { margin:0; opacity:.9; font-size:13px; }
.endpoint { display:flex; align-items:center; gap:12px; margin:18px 0; padding:12px 16px; background:#fff; border:1px solid var(--line); border-radius:10px; }
.method { background:var(--brand); color:#fff; font:700 11px Consolas,monospace; padding:3px 10px; border-radius:5px; }
.path { font:600 14px Consolas,monospace; color:#0f3d6e; }
.scope { margin-left:auto; font-size:12px; color:#8a95a3; }
.layout { display:grid; grid-template-columns:1fr 1fr; gap:16px; }
.card { background:#fff; border:1px solid var(--line); border-radius:12px; padding:20px 22px; }
.card h2 { font-size:15px; color:var(--brand-d); margin:0 0 16px; padding-left:9px; border-left:3px solid var(--brand); }
.field { display:block; margin-bottom:16px; }
.field > span { display:block; font-size:13px; font-weight:600; margin-bottom:6px; }
.field em { font-style:normal; font-size:11px; color:#8a95a3; font-weight:400; margin-left:6px; }
.field input { width:100%; padding:10px 12px; border:1px solid #d7e2dc; border-radius:7px; font-size:13px; outline:none; }
.field input:focus { border-color:var(--brand); box-shadow:0 0 0 3px rgba(14,159,110,.10); }
.field small { display:block; color:#8a95a3; font-size:11px; margin-top:5px; }
.btn { width:100%; background:var(--brand); color:#fff; border:0; border-radius:8px; padding:11px; font-size:14px; font-weight:600; cursor:pointer; }
.btn:hover { background:var(--brand-d); }
.btn:disabled { opacity:.6; cursor:not-allowed; }
.hint { font-size:11px; color:#8a95a3; margin-top:10px; }
.hint code { background:#f1f5f9; padding:1px 5px; border-radius:4px; }
.alert { padding:10px 12px; border-radius:7px; font-size:13px; margin-bottom:14px; }
.alert.success { background:#e7f8f1; color:var(--brand-d); }
.alert.error { background:#fee2e2; color:#b91c1c; }
.kv { display:grid; grid-template-columns:90px 1fr; gap:9px 12px; font-size:13px; margin-bottom:14px; }
.k { color:var(--sub); }
.v { word-break:break-all; }
.token-head { display:flex; justify-content:space-between; align-items:center; font-size:13px; margin-bottom:6px; }
.mini { border:1px solid var(--line); background:#fbfcfe; border-radius:5px; padding:3px 10px; font-size:11px; cursor:pointer; }
.token { background:#0f172a; color:#7dd3fc; border-radius:7px; padding:11px 13px; font-size:11px; word-break:break-all; line-height:1.6; }
.empty { color:#9aa6b5; font-size:13px; padding:26px 0; text-align:center; }
.refresh-box { margin-top:18px; padding-top:16px; border-top:1px dashed var(--line); }
.refresh-title { font-size:13px; font-weight:600; margin-bottom:9px; }
.refresh-title .mono { font-size:10px; color:#8a95a3; font-weight:400; margin-left:6px; }
.refresh-box input { width:100%; padding:9px 11px; border:1px solid #d7e2dc; border-radius:7px; font-size:12px; outline:none; margin-bottom:9px; }
.refresh-box input:focus { border-color:var(--brand); }
.refresh-btn { padding:8px; font-size:13px; }
.refresh-box .alert { margin:9px 0 0; }
.raw { margin-top:16px; }
.profile { margin-top:16px; }
.bind { margin-top:16px; }
.bind-form { display:grid; grid-template-columns:1fr 1fr; gap:16px; }
.bind-form .field { margin-bottom:14px; }
.bind-form select { width:100%; padding:10px 12px; border:1px solid #d7e2dc; border-radius:7px; font-size:13px; outline:none; background:#fff; }
.bind-form select:focus { border-color:var(--brand); box-shadow:0 0 0 3px rgba(14,159,110,.10); }
.bind .alert { margin:12px 0 0; }
.bind .kv { margin:14px 0 0; }
.poster { margin-top:16px; }
.poster .kv a { color:var(--brand-d); }
.poster-preview { margin-top:14px; text-align:center; }
.poster-preview img { max-width:280px; width:100%; border:1px solid var(--line); border-radius:10px; box-shadow:0 6px 20px rgba(15,23,42,.08); }
.geo { margin-top:16px; }
.service-tag { font-size:11px; color:#8a95a3; }
.quick-points { display:flex; align-items:center; gap:8px; flex-wrap:wrap; font-size:12px; color:var(--sub); margin-bottom:12px; }
.chip { border:1px solid var(--line); background:#f6faf8; color:var(--brand-d); border-radius:16px; padding:4px 11px; font-size:11px; cursor:pointer; }
.chip:hover { background:#e7f8f1; }
.geo .alert { margin:12px 0 0; }
.geo .kv { margin:14px 0 0; }
.route { margin-top:16px; }
.route .alert { margin:12px 0 0; }
.route .kv { margin:14px 0 0; }
.nearby { margin-top:16px; }
.nearby .alert { margin:12px 0 0; }
.nearby-list { margin-top:12px; display:grid; gap:10px; }
.nearby-item { border:1px solid var(--line); border-radius:10px; padding:12px 14px; background:#fbfdfc; }
.ni-head { display:flex; justify-content:space-between; align-items:center; font-size:13px; }
.ni-id { font-size:11px; color:#8a95a3; }
.ni-meta { display:flex; align-items:center; gap:10px; flex-wrap:wrap; font-size:11px; color:var(--sub); margin-top:8px; }
.ni-addr { font-size:11px; color:#8a95a3; margin-top:6px; }
.tag { border-radius:10px; padding:2px 8px; font-size:10px; font-weight:600; }
.tag-ok { background:#e7f8f1; color:#0f8a5f; }
.tag-off { background:#fff1e8; color:#c2591a; }
.banner { margin-top:16px; }
.banner .alert { margin:12px 0 0; }
.banner .fence-list { margin-top:12px; }
.banner-btn { width:auto; padding:9px 16px; font-size:12px; }
.products { margin-top:16px; }
.products .alert { margin:12px 0 0; }
.products .fence-list { margin-top:12px; }
.detail { margin-top:16px; }
.detail .alert { margin:12px 0 0; }
.detail .fence-list { margin-top:10px; }
.stock { margin-top:16px; }
.stock .alert { margin:12px 0 0; }
.stock .fence-filters { grid-template-columns:repeat(2,minmax(0,1fr)); }
.topup { margin-top:16px; }
.topup .alert { margin:12px 0 0; }
.topup .fence-filters { grid-template-columns:2fr 1fr; }
.topup .field textarea { width:100%; padding:9px 11px; border:1px solid #d7e2dc; border-radius:7px; font-size:12px; outline:none; resize:vertical; }
.topup .fence-list { margin-top:12px; }
@media (max-width:760px) { .topup .fence-filters { grid-template-columns:1fr; } }
.greeting { margin-top:16px; }
.greeting .alert { margin:12px 0 0; }
.greeting .fence-filters { grid-template-columns:1fr 1fr; }
.greeting .key-row { display:flex; gap:8px; }
.greeting .key-row input { flex:1; }
.greeting .mini { width:auto; padding:0 12px; white-space:nowrap; }
@media (max-width:760px) { .greeting .fence-filters { grid-template-columns:1fr; } }
.precheck { margin-top:16px; }
.precheck .alert { margin:12px 0 0; }
.precheck .fence-filters { grid-template-columns:1.5fr 1fr; }
.precheck .key-row { display:flex; gap:8px; }
.precheck .key-row input { flex:1; min-width:0; }
.precheck .field textarea { width:100%; padding:9px 11px; border:1px solid #d7e2dc; border-radius:7px; font-size:12px; outline:none; resize:vertical; }
.precheck .fence-list { margin-top:12px; }
@media (max-width:760px) { .precheck .fence-filters { grid-template-columns:1fr; } }
.delivery-tip { margin-top:16px; }
.delivery-tip .alert { margin:12px 0 0; }
.delivery-tip .mini { width:auto; padding:0 12px; white-space:nowrap; }
.delivery-tip .fence-filters { grid-template-columns:1fr 1fr; }
.delivery-tip .quick-points { margin-top:12px; }
@media (max-width:760px) { .delivery-tip .fence-filters { grid-template-columns:1fr; } }
.delivery-escalate { margin-top:16px; }
.delivery-escalate .alert { margin:12px 0 0; }
.delivery-escalate .mini { width:auto; padding:0 12px; white-space:nowrap; }
.delivery-escalate .fence-filters { grid-template-columns:repeat(2,minmax(0,1fr)); }
.delivery-escalate .quick-points { margin-top:12px; }
.delivery-escalate .field select { width:100%; padding:9px 11px; border:1px solid #d7e2dc; border-radius:7px; font-size:12px; background:#fff; }
@media (max-width:760px) { .delivery-escalate .fence-filters { grid-template-columns:1fr; } }
.delivery-callback { margin-top:16px; }
.delivery-callback .alert { margin:12px 0 0; }
.delivery-callback .mini { width:auto; padding:0 12px; white-space:nowrap; }
.delivery-callback .fence-filters { grid-template-columns:repeat(2,minmax(0,1fr)); }
.delivery-callback .key-row { display:flex; gap:8px; }
.delivery-callback .key-row input { flex:1; min-width:0; }
.delivery-callback .field select { width:100%; padding:9px 11px; border:1px solid #d7e2dc; border-radius:7px; font-size:12px; background:#fff; }
.delivery-callback .quick-points { margin-top:12px; }
@media (max-width:760px) { .delivery-callback .fence-filters { grid-template-columns:1fr; } }
.settlement-ledger { margin-top:16px; }
.settlement-ledger .alert { margin:12px 0 0; }
.settlement-ledger .mini { width:auto; padding:0 12px; white-space:nowrap; }
.settlement-ledger .fence-filters { grid-template-columns:repeat(2,minmax(0,1fr)); }
.settlement-ledger .key-row { display:flex; gap:8px; }
.settlement-ledger .key-row input { flex:1; min-width:0; }
.settlement-ledger .field select { width:100%; padding:9px 11px; border:1px solid #d7e2dc; border-radius:7px; font-size:12px; background:#fff; }
.settlement-ledger .quick-points { margin-top:12px; }
@media (max-width:760px) { .settlement-ledger .fence-filters { grid-template-columns:1fr; } }
.settlement-summary { margin-top:16px; }
.settlement-summary .alert { margin:12px 0 0; }
.settlement-summary .mini { width:auto; padding:0 12px; white-space:nowrap; }
.settlement-summary .fence-filters { grid-template-columns:repeat(2,minmax(0,1fr)); }
.settlement-summary .field select { width:100%; padding:9px 11px; border:1px solid #d7e2dc; border-radius:7px; font-size:12px; background:#fff; }
.settlement-summary .quick-points { margin-top:12px; }
@media (max-width:760px) { .settlement-summary .fence-filters { grid-template-columns:1fr; } }
.settlement-statements { margin-top:16px; }
.settlement-statements .alert { margin:12px 0 0; }
.settlement-statements .mini { width:auto; padding:0 12px; white-space:nowrap; }
.settlement-statements .fence-filters { grid-template-columns:repeat(2,minmax(0,1fr)); }
.settlement-statements .key-row { display:flex; gap:8px; }
.settlement-statements .key-row input { flex:1; min-width:0; }
.settlement-statements .field select { width:100%; padding:9px 11px; border:1px solid #d7e2dc; border-radius:7px; font-size:12px; background:#fff; }
.settlement-statements .quick-points { margin-top:12px; }
@media (max-width:760px) { .settlement-statements .fence-filters { grid-template-columns:1fr; } }
.statement-export { margin-top:16px; }
.statement-export .alert { margin:12px 0 0; }
.statement-export .mini { width:auto; padding:0 12px; white-space:nowrap; }
.statement-export .fence-filters { grid-template-columns:repeat(2,minmax(0,1fr)); }
.statement-export .key-row { display:flex; gap:8px; }
.statement-export .key-row input { flex:1; min-width:0; }
.statement-export .field select { width:100%; padding:9px 11px; border:1px solid #d7e2dc; border-radius:7px; font-size:12px; background:#fff; }
.statement-export .quick-points { margin-top:12px; }
.statement-export .export-result { display:flex; flex-wrap:wrap; align-items:center; gap:10px; margin-top:12px; padding:10px 12px; border:1px solid #d7e2dc; border-radius:8px; background:#f5faf7; font-size:12px; }
.statement-export .export-result .mini { margin-left:auto; }
@media (max-width:760px) { .statement-export .fence-filters { grid-template-columns:1fr; } }
.v2-profit-share { margin-top:16px; }
.v2-profit-share .alert { margin:12px 0 0; }
.v2-profit-share .mini { width:auto; padding:0 12px; white-space:nowrap; }
.v2-profit-share .fence-filters { grid-template-columns:repeat(2,minmax(0,1fr)); }
.v2-profit-share .field select { width:100%; padding:9px 11px; border:1px solid #d7e2dc; border-radius:7px; font-size:12px; background:#fff; }
.v2-profit-share .check-line { display:flex; align-items:center; gap:8px; padding:9px 11px; border:1px solid #d7e2dc; border-radius:7px; font-size:12px; background:#fff; cursor:pointer; }
.v2-profit-share .quick-points { margin-top:10px; }
@media (max-width:760px) { .v2-profit-share .fence-filters { grid-template-columns:1fr; } }
.v2-ps-callback { margin-top:16px; }
.v2-ps-callback .alert { margin:12px 0 0; }
.v2-ps-callback .mini { width:auto; padding:0 12px; white-space:nowrap; }
.v2-ps-callback .fence-filters { grid-template-columns:repeat(2,minmax(0,1fr)); }
.v2-ps-callback .hint-inline { display:block; margin:10px 0 0; line-height:1.5; }
.v2-ps-callback .quick-points { margin-top:12px; }
.v2-ps-callback .pscb-probe { display:grid; grid-template-columns:repeat(3,minmax(0,1fr)); gap:12px; margin-top:14px; }
.v2-ps-callback .probe-col h3 { font-size:12px; color:var(--sub); margin-bottom:8px; }
.v2-ps-callback .probe-col .fence-item { padding:9px 11px; font-size:11.5px; }
.v2-ps-callback .probe-col .fence-item .chip { margin-top:6px; }
@media (max-width:960px) { .v2-ps-callback .pscb-probe { grid-template-columns:1fr; } }
@media (max-width:760px) { .v2-ps-callback .fence-filters { grid-template-columns:1fr; } }
.admin-warehouses { margin-top:16px; }
.admin-warehouses .alert { margin:12px 0 0; }
.admin-warehouses .mini { width:auto; padding:0 12px; white-space:nowrap; }
.admin-warehouses .fence-filters { grid-template-columns:repeat(2,minmax(0,1fr)); }
.admin-warehouses .key-row { display:flex; gap:8px; }
.admin-warehouses .key-row input { flex:1; min-width:0; }
.admin-warehouses .field select { width:100%; padding:9px 11px; border:1px solid #d7e2dc; border-radius:7px; font-size:12px; background:#fff; }
.admin-warehouses .quick-points { margin-top:12px; }
.admin-warehouses .quick-points input { padding:8px 10px; border:1px solid #d7e2dc; border-radius:7px; font-size:12px; min-width:180px; }
.admin-warehouses .fence-list { margin-top:12px; }
@media (max-width:760px) { .admin-warehouses .fence-filters { grid-template-columns:1fr; } }
.admin-products { margin-top:16px; }
.admin-products .alert { margin:12px 0 0; }
.admin-products .mini { width:auto; padding:0 12px; white-space:nowrap; }
.admin-products .fence-filters { grid-template-columns:repeat(2,minmax(0,1fr)); }
.admin-products .key-row { display:flex; gap:8px; }
.admin-products .key-row input { flex:1; min-width:0; }
.admin-products .field select { width:100%; padding:9px 11px; border:1px solid #d7e2dc; border-radius:7px; font-size:12px; background:#fff; }
.admin-products .quick-points { margin-top:12px; }
.admin-products .fence-list { margin-top:12px; }
@media (max-width:760px) { .admin-products .fence-filters { grid-template-columns:1fr; } }
.admin-product-create { margin-top:16px; }
.admin-product-create .fence-filters { grid-template-columns:repeat(2,minmax(0,1fr)); }
.admin-product-create .field select { width:100%; padding:9px 11px; border:1px solid #d7e2dc; border-radius:7px; font-size:12px; background:#fff; }
.admin-product-create .quick-points { margin-top:12px; }
@media (max-width:760px) { .admin-product-create .fence-filters { grid-template-columns:1fr; } }
.admin-product-update { margin-top:16px; }
.admin-product-update .fence-filters { grid-template-columns:repeat(2,minmax(0,1fr)); }
.admin-product-update .field select { width:100%; padding:9px 11px; border:1px solid #d7e2dc; border-radius:7px; font-size:12px; background:#fff; }
.admin-product-update .quick-points { margin-top:12px; }
@media (max-width:760px) { .admin-product-update .fence-filters { grid-template-columns:1fr; } }
.admin-orders { margin-top:16px; }
.admin-orders .alert { margin:12px 0 0; }
.admin-orders .mini { width:auto; padding:0 12px; white-space:nowrap; }
.admin-orders .fence-filters { grid-template-columns:repeat(3,minmax(0,1fr)); }
.admin-orders .key-row { display:flex; gap:8px; }
.admin-orders .key-row input { flex:1; min-width:0; }
.admin-orders .field select { width:100%; padding:9px 11px; border:1px solid #d7e2dc; border-radius:7px; font-size:12px; background:#fff; }
.admin-orders .check-line { display:flex; align-items:center; gap:8px; padding:9px 11px; border:1px solid #d7e2dc; border-radius:7px; font-size:12px; background:#fff; cursor:pointer; }
.admin-orders .check-line input[type="checkbox"] { width:auto; }
.admin-orders .quick-points { margin-top:12px; }
.admin-orders .fence-list { margin-top:12px; }
@media (max-width:760px) { .admin-orders .fence-filters { grid-template-columns:1fr 1fr; } }
.admin-intervene { margin-top:16px; }
.admin-intervene .alert { margin:12px 0 0; }
.admin-intervene .mini { width:auto; padding:0 12px; white-space:nowrap; }
.admin-intervene .fence-filters { grid-template-columns:repeat(2,minmax(0,1fr)); }
.admin-intervene .field select { width:100%; padding:9px 11px; border:1px solid #d7e2dc; border-radius:7px; font-size:12px; background:#fff; }
.admin-intervene .quick-points { margin-top:12px; }
@media (max-width:760px) { .admin-intervene .fence-filters { grid-template-columns:1fr; } }
.admin-dashboard { margin-top:16px; }
.admin-dashboard .alert { margin:12px 0 0; }
.admin-dashboard .mini { width:auto; padding:0 12px; white-space:nowrap; }
.admin-dashboard .fence-filters { grid-template-columns:repeat(2,minmax(0,1fr)); }
.admin-dashboard .quick-points { margin-top:12px; }
.admin-dashboard .dash-kpis { display:grid; grid-template-columns:repeat(4,minmax(0,1fr)); gap:10px; margin-top:14px; }
.admin-dashboard .dash-kpi { border:1px solid var(--line); border-radius:10px; padding:12px 14px; background:#fbfdfc; }
.admin-dashboard .dash-kpi span { display:block; font-size:11px; color:var(--sub); }
.admin-dashboard .dash-kpi strong { display:block; font-size:18px; color:var(--brand-d); margin-top:6px; }
.admin-dashboard .dash-split { display:flex; flex-wrap:wrap; gap:14px; margin-top:12px; font-size:12px; color:var(--sub); }
.admin-dashboard .dash-trend { margin-top:12px; display:grid; gap:7px; }
.admin-dashboard .dash-trend-row { display:grid; grid-template-columns:96px 1fr 110px; align-items:center; gap:10px; font-size:11.5px; }
.admin-dashboard .dash-date { color:var(--sub); }
.admin-dashboard .dash-bar { height:8px; background:#eef5f1; border-radius:6px; overflow:hidden; }
.admin-dashboard .dash-bar i { display:block; height:100%; background:var(--brand); border-radius:6px; }
.admin-dashboard .dash-val { text-align:right; color:var(--sub); }
@media (max-width:760px) { .admin-dashboard .fence-filters { grid-template-columns:1fr; } .admin-dashboard .dash-kpis { grid-template-columns:1fr 1fr; } }
.admin-fulfillment-report { margin-top:16px; }
.admin-fulfillment-report .alert { margin:12px 0 0; }
.admin-fulfillment-report .mini { width:auto; padding:0 12px; white-space:nowrap; }
.admin-fulfillment-report .fence-filters { grid-template-columns:repeat(2,minmax(0,1fr)); }
.admin-fulfillment-report .quick-points { margin-top:12px; }
.admin-fulfillment-report .dash-kpis { display:grid; grid-template-columns:repeat(4,minmax(0,1fr)); gap:10px; margin-top:14px; }
.admin-fulfillment-report .dash-kpi { border:1px solid var(--line); border-radius:10px; padding:12px 14px; background:#fbfdfc; }
.admin-fulfillment-report .dash-kpi span { display:block; font-size:11px; color:var(--sub); }
.admin-fulfillment-report .dash-kpi strong { display:block; font-size:18px; color:var(--brand-d); margin-top:6px; }
.admin-fulfillment-report .dash-split { display:flex; flex-wrap:wrap; gap:14px; margin-top:12px; font-size:12px; color:var(--sub); }
@media (max-width:760px) { .admin-fulfillment-report .fence-filters { grid-template-columns:1fr; } .admin-fulfillment-report .dash-kpis { grid-template-columns:1fr 1fr; } }
.admin-audit-logs { margin-top:16px; }
.admin-audit-logs .alert { margin:12px 0 0; }
.admin-audit-logs .mini { width:auto; padding:0 12px; white-space:nowrap; }
.admin-audit-logs .fence-filters { grid-template-columns:repeat(4,minmax(0,1fr)); }
.admin-audit-logs .quick-points { margin-top:12px; }
.admin-audit-logs .dash-split { margin-top:12px; }
.admin-audit-logs .audit-table-wrap { margin-top:12px; overflow-x:auto; border:1px solid var(--line); border-radius:10px; }
.admin-audit-logs .audit-table { width:100%; border-collapse:collapse; font-size:12px; }
.admin-audit-logs .audit-table th, .admin-audit-logs .audit-table td { padding:8px 10px; border-bottom:1px solid var(--line); text-align:left; white-space:nowrap; }
.admin-audit-logs .audit-table th { background:#f4f8f6; color:var(--sub); font-weight:600; }
.admin-audit-logs .audit-table tr:last-child td { border-bottom:0; }
.admin-audit-logs .audit-table small { color:var(--sub); }
@media (max-width:760px) { .admin-audit-logs .fence-filters { grid-template-columns:1fr 1fr; } }
.voice-call { margin-top:16px; }
.voice-call .alert { margin:12px 0 0; }
.voice-call .mini { width:auto; padding:0 12px; white-space:nowrap; }
.voice-call .fence-filters { grid-template-columns:repeat(5,minmax(0,1fr)); }
.voice-call .quick-points { margin-top:12px; }
.voice-call .dash-split { margin-top:12px; }
@media (max-width:760px) { .voice-call .fence-filters { grid-template-columns:1fr 1fr; } }
.voice-call-detail { margin-top:16px; }
.voice-call-detail .alert { margin:12px 0 0; }
.voice-call-detail .mini { width:auto; padding:0 12px; white-space:nowrap; }
.voice-call-detail .fence-filters { grid-template-columns:1fr 2fr; }
.voice-call-detail .quick-points { margin-top:12px; }
.voice-call-detail .dash-split { margin-top:12px; }
@media (max-width:760px) { .voice-call-detail .fence-filters { grid-template-columns:1fr; } }
.notification { margin-top:16px; }
.notification .alert { margin:12px 0 0; }
.notification .mini { width:auto; padding:0 12px; white-space:nowrap; }
.notification .fence-filters { grid-template-columns:repeat(5,minmax(0,1fr)); }
.notification .quick-points { margin-top:12px; }
.notification .dash-split { margin-top:12px; }
@media (max-width:760px) { .notification .fence-filters { grid-template-columns:1fr 1fr; } }
.create-order { margin-top:16px; }
.create-order .alert { margin:12px 0 0; }
.create-order .fence-filters { grid-template-columns:1fr 1fr; }
.create-order .key-row { display:flex; gap:8px; }
.create-order .key-row input { flex:1; min-width:0; }
.create-order .mini { width:auto; padding:0 12px; white-space:nowrap; }
.create-order .field textarea { width:100%; padding:9px 11px; border:1px solid #d7e2dc; border-radius:7px; font-size:12px; outline:none; resize:vertical; }
.create-order .fence-list { margin-top:12px; }
@media (max-width:760px) { .create-order .fence-filters { grid-template-columns:1fr; } }
.order-list { margin-top:16px; }
.order-list .alert { margin:12px 0 0; }
.order-list .fence-filters { grid-template-columns:1fr 1fr; }
.order-list .key-row { display:flex; gap:8px; }
.order-list .key-row input { flex:1; min-width:0; }
.order-list .field select { width:100%; padding:9px 11px; border:1px solid #d7e2dc; border-radius:7px; font-size:12px; background:#fff; }
.order-list .mini { width:auto; padding:0 12px; white-space:nowrap; }
.order-list .fence-list { margin-top:12px; }
@media (max-width:760px) { .order-list .fence-filters { grid-template-columns:1fr; } }
.order-detail { margin-top:16px; }
.order-detail .alert { margin:12px 0 0; }
.order-detail .fence-filters { grid-template-columns:1fr; }
.order-detail .mini { width:auto; padding:0 12px; white-space:nowrap; margin-left:10px; }
.order-detail .fence-list { margin-top:12px; }
.pay-order { margin-top:16px; }
.pay-order .alert { margin:12px 0 0; }
.pay-order .fence-filters { grid-template-columns:1fr 1fr; }
.pay-order .field select { width:100%; padding:9px 11px; border:1px solid #d7e2dc; border-radius:7px; font-size:12px; background:#fff; }
.pay-order .mini { width:auto; padding:0 12px; white-space:nowrap; }
.pay-order .fence-list { margin-top:12px; }
@media (max-width:760px) { .pay-order .fence-filters { grid-template-columns:1fr; } }
.cancel-order { margin-top:16px; }
.cancel-order .alert { margin:12px 0 0; }
.cancel-order .mini { width:auto; padding:0 12px; white-space:nowrap; }
@media (max-width:760px) { .cancel-order .fence-filters { grid-template-columns:1fr; } }
.refund-order { margin-top:16px; }
.refund-order .alert { margin:12px 0 0; }
.refund-order .key-row { display:flex; gap:8px; }
.refund-order .key-row input { flex:1; min-width:0; }
.refund-order .mini { width:auto; padding:0 12px; white-space:nowrap; }
.refund-order .fence-list { margin-top:12px; }
@media (max-width:760px) { .refund-order .fence-filters { grid-template-columns:1fr; } }
.receipt-order { margin-top:16px; }
.receipt-order .alert { margin:12px 0 0; }
.receipt-order .mini { width:auto; padding:0 12px; white-space:nowrap; }
.receipt-order .field select { width:100%; padding:9px 11px; border:1px solid #d7e2dc; border-radius:7px; font-size:12px; background:#fff; }
@media (max-width:760px) { .receipt-order .fence-filters { grid-template-columns:1fr; } }
.status-log { margin-top:16px; }
.status-log .alert { margin:12px 0 0; }
.status-log .mini { width:auto; padding:0 12px; white-space:nowrap; }
.status-log .field select { width:100%; padding:9px 11px; border:1px solid #d7e2dc; border-radius:7px; font-size:12px; background:#fff; }
.status-log .fence-list { margin-top:12px; }
@media (max-width:760px) { .status-log .fence-filters { grid-template-columns:1fr; } }
.payment-callback { margin-top:16px; }
.payment-callback .alert { margin:12px 0 0; }
.payment-callback .mini { width:auto; padding:0 12px; white-space:nowrap; }
.payment-callback .field select { width:100%; padding:9px 11px; border:1px solid #d7e2dc; border-radius:7px; font-size:12px; background:#fff; }
.payment-callback .hint-inline { display:block; margin:10px 0 0; line-height:1.5; }
@media (max-width:760px) { .payment-callback .fence-filters { grid-template-columns:1fr 1fr; } }
.fence { margin-top:16px; }
.fence .alert { margin:12px 0 0; }
.fence-filters { display:grid; grid-template-columns:repeat(4,minmax(0,1fr)); gap:10px; margin-top:12px; }
.fence-filters .field { margin:0; }
.fence-list { margin-top:12px; display:grid; gap:10px; }
.fence-item { border:1px solid var(--line); border-radius:10px; padding:12px 14px; background:#fbfdfc; }
.fence-item .chip { margin-top:8px; }
.fence-write { margin-top:18px; padding-top:16px; border-top:1px dashed var(--line); }
.fence-write h3 { font-size:14px; margin-bottom:6px; }
.fence-write h3 .mono { font-size:10px; color:#8a95a3; font-weight:400; margin-left:6px; }
.fence-write .field textarea { width:100%; padding:9px 11px; border:1px solid #d7e2dc; border-radius:7px; font-size:12px; outline:none; resize:vertical; }
.fence-write .field textarea:focus { border-color:var(--brand); }
.fence-write .quick-points { margin-bottom:12px; }
.fence-write .btn { width:auto; padding:9px 16px; font-size:12px; }
.fence-write .btn.danger { background:#d9483b; }
.fence-write .btn.danger:hover { background:#b9372c; }
.chip.active { background:var(--brand); color:#fff; border-color:var(--brand); }
.hint-inline { font-size:11px; color:#8a95a3; margin-left:6px; }
@media (max-width:760px) { .fence-filters { grid-template-columns:1fr 1fr; } }
.profile-head { display:flex; justify-content:space-between; align-items:center; }
.profile-head h2 { margin-bottom:0; }
.profile-head .mono { font-size:10px; color:#8a95a3; font-weight:400; margin-left:6px; }
.raw-label { font-size:11px; color:var(--sub); margin-bottom:6px; }
.raw-label.second { margin-top:14px; }
.raw pre { background:#0f172a; color:#cbd5e1; border-radius:8px; padding:14px 16px; font-size:11.5px; line-height:1.6; overflow:auto; margin:0; }
footer { text-align:center; color:#8a95a3; font-size:11px; margin-top:22px; }
@media (max-width:760px) { .layout { grid-template-columns:1fr; } .bind-form { grid-template-columns:1fr; } }
</style>
