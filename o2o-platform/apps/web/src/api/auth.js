import axios from 'axios'

const request = axios.create({
  baseURL: '/api',
  timeout: 10000
})

// 所有 POST 写接口必须携带 Idempotency-Key（UUID）
request.interceptors.request.use((config) => {
  if (config.headers['X-Skip-Auto-Idempotency']) {
    delete config.headers['X-Skip-Auto-Idempotency']
    return config
  }
  if (config.method === 'post' && !config.headers['Idempotency-Key']) {
    config.headers['Idempotency-Key'] = crypto.randomUUID()
  }
  return config
})

export function wxLogin(data) {
  return request.post('/v1/auth/wx-login', data)
}

export function refreshToken(token, refreshTokenValue) {
  return request.post('/v1/auth/refresh',
    refreshTokenValue ? { refreshToken: refreshTokenValue } : {},
    { headers: { Authorization: `Bearer ${token}` } })
}

export function getUserProfile(token) {
  return request.get('/v1/users/me', {
    headers: { Authorization: `Bearer ${token}` }
  })
}

export function bindReferral(token, data) {
  return request.post('/v1/referral/bind', data, {
    headers: { Authorization: `Bearer ${token}` }
  })
}

export function generatePoster(token, data) {
  return request.post('/v1/referral/poster', data, {
    headers: { Authorization: `Bearer ${token}` }
  })
}

export function reverseGeo(token, lng, lat) {
  return request.get('/v1/geo/reverse', {
    params: { lng, lat },
    headers: { Authorization: `Bearer ${token}` }
  })
}

export function routeWarehouse(token, params) {
  return request.get('/v1/warehouses/route', {
    params,
    headers: { Authorization: `Bearer ${token}` }
  })
}

export function nearbyWarehouses(token, params) {
  return request.get('/v1/warehouses/nearby', {
    params,
    headers: { Authorization: `Bearer ${token}` }
  })
}

export function getMockToken(role = 'HQ', userId) {
  return axios.get('/mock/token', { params: userId ? { role, userId } : { role } })
}

export function getFences(token, params) {
  return request.get('/v1/fences', {
    params,
    headers: { Authorization: `Bearer ${token}` }
  })
}

export function createFence(token, data) {
  return request.post('/v1/fences', data, {
    headers: { Authorization: `Bearer ${token}` }
  })
}

export function updateFence(token, id, data) {
  return request.put(`/v1/fences/${id}`, data, {
    headers: { Authorization: `Bearer ${token}` }
  })
}

export function deleteFence(token, id) {
  return request.delete(`/v1/fences/${id}`, {
    headers: { Authorization: `Bearer ${token}` }
  })
}

export function getBanners(position) {
  return request.get('/v1/banners', { params: { position } })
}

export function getProducts(params) {
  return request.get('/v1/products', { params })
}

export function getProductDetail(id) {
  return request.get(`/v1/products/${encodeURIComponent(id)}`)
}

export function getProductStock(token, id, warehouseId) {
  return request.get(`/v1/products/${encodeURIComponent(id)}/stock`, {
    params: { warehouseId },
    headers: { Authorization: `Bearer ${token}` }
  })
}

export function topupSuggest(token, data) {
  return request.post('/v1/cart/topup-suggest', data, {
    headers: { Authorization: `Bearer ${token}` }
  })
}

export function submitGreetingCard(token, data, idempotencyKey) {
  return request.post('/v1/greeting-cards', data, {
    headers: {
      Authorization: `Bearer ${token}`,
      'Idempotency-Key': idempotencyKey
    }
  })
}

export function precheckOrder(token, data) {
  return request.post('/v1/orders/precheck', data, {
    headers: { Authorization: `Bearer ${token}` }
  })
}

export function createOrder(token, data, idempotencyKey) {
  return request.post('/v1/orders', data, {
    headers: {
      Authorization: `Bearer ${token}`,
      'Idempotency-Key': idempotencyKey
    }
  })
}

export function getOrders(token, params) {
  return request.get('/v1/orders', {
    params,
    headers: { Authorization: `Bearer ${token}` }
  })
}

export function getOrderDetail(token, orderNo) {
  return request.get(`/v1/orders/${encodeURIComponent(orderNo)}`, {
    headers: { Authorization: `Bearer ${token}` }
  })
}

export function payOrder(token, orderNo, channel = 'WECHAT_PAY') {
  return request.post(`/v1/orders/${encodeURIComponent(orderNo)}/pay`, { channel }, {
    headers: { Authorization: `Bearer ${token}` }
  })
}

export function cancelOrder(token, orderNo, reason) {
  return request.post(`/v1/orders/${encodeURIComponent(orderNo)}/cancel`, { reason }, {
    headers: { Authorization: `Bearer ${token}` }
  })
}

export function refundOrder(token, orderNo, data, idempotencyKey) {
  const headers = { Authorization: `Bearer ${token}` }
  if (idempotencyKey) headers['Idempotency-Key'] = idempotencyKey
  return request.post(`/v1/orders/${encodeURIComponent(orderNo)}/refund`, data, { headers })
}

export function confirmReceipt(token, orderNo) {
  return request.post(`/v1/orders/${encodeURIComponent(orderNo)}/confirm-receipt`, {}, {
    headers: { Authorization: `Bearer ${token}` }
  })
}

export function getOrderStatusLog(token, orderNo) {
  return request.get(`/v1/orders/${encodeURIComponent(orderNo)}/status-log`, {
    headers: { Authorization: `Bearer ${token}` }
  })
}

export function getCallbackSign(payNo, orderNo, result, amount, timestamp) {
  const params = { payNo, orderNo, result, amount }
  if (timestamp) params.timestamp = timestamp
  return request.get('/mock/callback-sign', { params })
}

export function sendPaymentCallback(data, sign, timestamp) {
  return request.post('/v1/callbacks/payment', data, {
    headers: { 'X-Sign': sign, 'X-Timestamp': timestamp }
  })
}

export function getRefundCallbackSign(refundNo, orderNo, result, amount, timestamp) {
  const params = { refundNo, orderNo, result, amount }
  if (timestamp) params.timestamp = timestamp
  return request.get('/mock/refund-callback-sign', { params })
}

export function sendRefundCallback(data, sign, timestamp) {
  return request.post('/v1/callbacks/refund', data, {
    headers: { 'X-Sign': sign, 'X-Timestamp': timestamp }
  })
}

export function createDelivery(token, data, failProvider) {
  const headers = { Authorization: `Bearer ${token}` }
  if (failProvider) headers['X-Mock-Fail-Provider'] = failProvider
  return request.post('/v1/deliveries', data, { headers })
}

export function getDeliveryTrack(token, deliveryNo) {
  return request.get(`/v1/deliveries/${encodeURIComponent(deliveryNo)}/track`, {
    headers: { Authorization: `Bearer ${token}` }
  })
}

export function addDeliveryTip(token, deliveryNo, amount, idempotencyKey) {
  const headers = {}
  if (token) headers.Authorization = `Bearer ${token}`
  if (idempotencyKey) headers['Idempotency-Key'] = idempotencyKey
  return request.post(`/v1/deliveries/${encodeURIComponent(deliveryNo)}/tip`, { amount }, { headers })
}

export function escalateDelivery(token, deliveryNo, data, idempotencyKey, failProvider) {
  const headers = {}
  if (token) headers.Authorization = `Bearer ${token}`
  if (idempotencyKey) headers['Idempotency-Key'] = idempotencyKey
  if (failProvider) headers['X-Mock-Fail-Provider'] = failProvider
  return request.post(`/v1/deliveries/${encodeURIComponent(deliveryNo)}/escalate`, data, { headers })
}

export function getDeliveryCallbackSign(deliveryNo, status, occurredAt, lng, lat, timestamp) {
  const params = { deliveryNo, status }
  if (occurredAt) params.occurredAt = occurredAt
  if (lng) params.lng = lng
  if (lat) params.lat = lat
  if (timestamp) params.timestamp = timestamp
  return request.get('/mock/delivery-callback-sign', { params })
}

export function sendDeliveryCallback(data, sign, timestamp) {
  return request.post('/v1/callbacks/delivery', data, {
    headers: { 'X-Sign': sign, 'X-Timestamp': timestamp }
  })
}

export function getSettlementLedger(token, params = {}) {
  const headers = {}
  if (token) headers.Authorization = `Bearer ${token}`
  return request.get('/v1/settlements/ledger', { params, headers })
}

export function getSettlementSummary(token, params = {}) {
  const headers = {}
  if (token) headers.Authorization = `Bearer ${token}`
  return request.get('/v1/settlements/summary', { params, headers })
}

export function getSettlementStatements(token, params = {}) {
  const headers = {}
  if (token) headers.Authorization = `Bearer ${token}`
  return request.get('/v1/settlements/statements', { params, headers })
}

export function exportStatements(token, data, idempotencyKey) {
  const headers = {}
  if (token) headers.Authorization = `Bearer ${token}`
  if (idempotencyKey) headers['Idempotency-Key'] = idempotencyKey
  return request.post('/v1/settlements/statements/export', data, { headers })
}

export function getExportTask(token, taskId) {
  const headers = {}
  if (token) headers.Authorization = `Bearer ${token}`
  return request.get(`/v1/settlements/statements/export/${encodeURIComponent(taskId)}`, { headers })
}

export function downloadExportTask(token, taskId) {
  const headers = {}
  if (token) headers.Authorization = `Bearer ${token}`
  return request.get(`/v1/settlements/statements/export/${encodeURIComponent(taskId)}/download`, {
    headers,
    responseType: 'blob'
  })
}

export function executeProfitShare(token, orderNo, idempotencyKey, skipDelay, failProvider) {
  const headers = {}
  if (token) headers.Authorization = `Bearer ${token}`
  if (idempotencyKey) headers['Idempotency-Key'] = idempotencyKey
  else headers['X-Skip-Auto-Idempotency'] = 'true'
  if (skipDelay) headers['X-Mock-Skip-Delay'] = 'true'
  if (failProvider) headers['X-Mock-Fail-Provider'] = failProvider
  return request.post('/v2/profit-share/execute', { orderNo }, { headers })
}

export function rollbackProfitShare(token, orderNo, refundNo, failProvider) {
  const headers = {}
  if (token) headers.Authorization = `Bearer ${token}`
  if (failProvider) headers['X-Mock-Fail-Provider'] = failProvider
  return request.post('/v2/profit-share/rollback', { orderNo, refundNo }, { headers })
}

export function getProfitShareCallbackSign(params) {
  return request.get('/mock/profit-share-callback-sign', { params })
}

export function sendProfitShareCallback(data, sign, timestamp) {
  return request.post('/v2/callbacks/profit-share', data, {
    headers: { 'X-Sign': sign, 'X-Timestamp': timestamp }
  })
}

export function getProfitShareCallbackState() {
  return request.get('/mock/profit-share-callback-state')
}

export function getAdminWarehouses(token, params = {}) {
  const headers = {}
  if (token) headers.Authorization = `Bearer ${token}`
  return request.get('/v1/admin/warehouses', { params, headers })
}

export function createAdminWarehouse(token, data, idempotencyKey) {
  const headers = {}
  if (token) headers.Authorization = `Bearer ${token}`
  if (idempotencyKey) headers['Idempotency-Key'] = idempotencyKey
  else headers['X-Skip-Auto-Idempotency'] = 'true'
  return request.post('/v1/admin/warehouses', data, { headers })
}

export function auditAdminWarehouse(token, id, data) {
  return request.put(`/v1/admin/warehouses/${encodeURIComponent(id)}/audit`, data, {
    headers: { Authorization: `Bearer ${token}` }
  })
}

export function updateAdminWarehouseStatus(token, id, status) {
  return request.put(`/v1/admin/warehouses/${encodeURIComponent(id)}/status`, { status }, {
    headers: { Authorization: `Bearer ${token}` }
  })
}

export function getAdminProducts(token, params = {}) {
  return request.get('/v1/admin/products', {
    params,
    headers: { Authorization: `Bearer ${token}` }
  })
}

export function createAdminProduct(token, data, idempotencyKey) {
  const headers = {}
  if (token) headers.Authorization = `Bearer ${token}`
  if (idempotencyKey) headers['Idempotency-Key'] = idempotencyKey
  else headers['X-Skip-Auto-Idempotency'] = 'true'
  return request.post('/v1/admin/products', data, { headers })
}

export function updateAdminProduct(token, id, data) {
  return request.put(`/v1/admin/products/${encodeURIComponent(id)}`, data, {
    headers: { Authorization: `Bearer ${token}` }
  })
}

export function getAdminOrders(token, params = {}) {
  const headers = {}
  if (token) headers.Authorization = `Bearer ${token}`
  return request.get('/v1/admin/orders', { params, headers })
}

export function interveneAdminOrder(token, orderNo, data, idempotencyKey) {
  const headers = {}
  if (token) headers.Authorization = `Bearer ${token}`
  if (idempotencyKey) headers['Idempotency-Key'] = idempotencyKey
  else headers['X-Skip-Auto-Idempotency'] = 'true'
  return request.post(`/v1/admin/orders/${encodeURIComponent(orderNo)}/intervene`, data, { headers })
}

export function getAdminDashboardOverview(token, days = 7) {
  const headers = {}
  if (token) headers.Authorization = `Bearer ${token}`
  return request.get('/v1/admin/dashboard/overview', { params: { days }, headers })
}

export function getAdminFulfillmentReport(token) {
  const headers = {}
  if (token) headers.Authorization = `Bearer ${token}`
  return request.get('/v1/admin/reports/fulfillment', { headers })
}

export function getAdminAuditLogs(token, params = {}) {
  const headers = {}
  if (token) headers.Authorization = `Bearer ${token}`
  return request.get('/v1/admin/audit-logs', { params, headers })
}

export function createVoiceCall(token, data, idempotencyKey) {
  const headers = {}
  if (token) headers.Authorization = `Bearer ${token}`
  if (idempotencyKey) headers['Idempotency-Key'] = idempotencyKey
  else headers['X-Skip-Auto-Idempotency'] = 'true'
  return request.post('/v1/voice-calls', data, { headers })
}

export function getVoiceCall(token, id) {
  const headers = {}
  if (token) headers.Authorization = `Bearer ${token}`
  return request.get(`/v1/voice-calls/${encodeURIComponent(id)}`, { headers })
}

export function createNotification(token, data, idempotencyKey) {
  const headers = {}
  if (token) headers.Authorization = `Bearer ${token}`
  if (idempotencyKey) headers['Idempotency-Key'] = idempotencyKey
  else headers['X-Skip-Auto-Idempotency'] = 'true'
  return request.post('/v1/notifications', data, { headers })
}
