<script setup>
import { computed, onUnmounted, reactive, ref } from 'vue'
import { confirmReceipt, createOrder, getDeliveryTrack, getOrderDetail, getBanners, getProducts, getProductDetail, getProductStock, precheckOrder, routeWarehouse, submitGreetingCard, topupSuggest } from './api/auth'

const props = defineProps({ token: String })
const stores = [
  { name: '南山科技园', lng: 113.95, lat: 22.54 },
  { name: '福田中心', lng: 114.06, lat: 22.55 }
]
const selected = ref(0)
const device = ref(null)
const locationForOrder = () => selected.value === -1 ? device.value : stores[selected.value]
const keyword = ref(new URLSearchParams(window.location.search).get('productId') || '')
const warehouse = ref(null)
const banners = ref([])
const products = ref([])
const total = ref(0)
const page = ref(0)
const busy = ref(false)
const error = ref('')
const active = ref(null)
const receipt = ref('')
const orderNumber = ref('')
const fulfillment = ref(null)
const liveTrack = ref(null)
const secondsLeft = ref(0)
const trackError = ref('')
let polling
let clock
let trackingGeneration = 0

function stopTracking() {
  trackingGeneration++
  clearInterval(polling)
  clearInterval(clock)
}

onUnmounted(stopTracking)

function watchOrder() {
  stopTracking()
  fulfillment.value = null
  liveTrack.value = null
  const id = orderNumber.value.trim()
  const ticket = trackingGeneration
  let pollingNow = false
  const poll = async () => {
    if (pollingNow) return
    pollingNow = true
    try {
      const detail = await value(getOrderDetail(props.token, id))
      const track = detail.deliveryNo ? await value(getDeliveryTrack(props.token, detail.deliveryNo)) : null
      if (ticket !== trackingGeneration) return
      fulfillment.value = detail
      liveTrack.value = track
      secondsLeft.value = track?.remainSeconds || 0
      trackError.value = ''
      if (['COMPLETED', 'CANCELLED', 'REFUNDING', 'REFUNDED'].includes(detail.status)) stopTracking()
    } catch (failure) {
      if (ticket === trackingGeneration) trackError.value = message(failure)
    } finally {
      pollingNow = false
    }
  }
  polling = setInterval(poll, 10000)
  clock = setInterval(() => { secondsLeft.value = Math.max(0, secondsLeft.value - 1) }, 1000)
  void poll()
}

async function receiveOrder() {
  if (!fulfillment.value) return
  try {
    await value(confirmReceipt(props.token, fulfillment.value.orderNo))
    watchOrder()
  } catch (failure) {
    trackError.value = message(failure)
  }
}

let generation = 0
let activeSearch = ''
const more = computed(() => products.value.length < total.value)
const value = async request => {
  const { data } = await request
  if (data.code !== 0) throw new Error(data.message)
  return data.data
}
const message = failure => failure.response?.data?.message || failure.message

async function load(reset = false, findWarehouse = false) {
  if (!reset && busy.value) return
  const current = ++generation
  busy.value = true
  error.value = ''
  if (reset) {
    products.value = []
    total.value = 0
    page.value = 0
    active.value = null
    receipt.value = ''
    activeSearch = keyword.value.trim()
  }
  try {
    if (findWarehouse) {
      warehouse.value = null
      banners.value = []
      const { lng, lat } = locationForOrder()
      const route = await value(routeWarehouse(props.token, { lng, lat }))
      if (current !== generation) return
      warehouse.value = route
      value(getBanners('HOME_TOP')).then(items => {
        if (current === generation) banners.value = items
      }).catch(() => { if (current === generation) banners.value = [] })
    }
    if (!warehouse.value) return
    const next = page.value + 1
    const result = await value(getProducts({ warehouseId: warehouse.value.warehouseId,
      keyword: activeSearch || undefined, page: next, pageSize: 4 }))
    if (current !== generation) return
    const seen = new Set(products.value.map(product => product.spuId))
    products.value.push(...result.list.filter(product => !seen.has(product.spuId)))
    page.value = next
    total.value = result.list.length < 4 ? products.value.length : result.total
  } catch (failure) {
    if (current === generation) error.value = message(failure)
  } finally {
    if (current === generation) busy.value = false
  }
}

function locate() {
  if (!navigator.geolocation) {
    error.value = '此浏览器无法获取定位，请手动选址'
    return
  }
  navigator.geolocation.getCurrentPosition(({ coords }) => {
    device.value = { lng: coords.longitude, lat: coords.latitude }
    selected.value = -1
    load(true, true)
  }, () => { error.value = '无法获取定位，请手动选址' }, { timeout: 8000 })
}

async function open(product) {
  const shop = warehouse.value
  const location = locationForOrder()
  const order = reactive({ product, shop, location, busy: true, quote: null, error: '', key: '', payload: null,
    receiver: '', phone: '', detail: '', greeting: '', bundle: [], supportCard: false, topup: null })
  active.value = order
  receipt.value = ''
  try {
    const [stock, detail] = await Promise.all([
      value(getProductStock(props.token, product.spuId, shop.warehouseId)),
      value(getProductDetail(product.spuId))
    ])
    order.bundle = detail.bundleItems || []
    order.supportCard = detail.supportGreetingCard
    const available = shop.supportedSkus
    const skuId = stock.skuId.split(',').find(sku => available.includes(sku))
    if (!skuId || stock.available < 1) throw new Error('商品库存不足，请刷新列表')
    order.items = [{ skuId, qty: 1 }]
    const { lng, lat } = location
    order.quote = await value(precheckOrder(props.token, { items: order.items, lng, lat }))
    order.topup = await value(topupSuggest(props.token, { items: order.items, warehouseId: shop.warehouseId }))
    if (order.quote.warehouseId !== shop.warehouseId) {
      order.quote = null
      throw new Error('配送仓已变化，请重新选择位置')
    }
  } catch (failure) {
    order.error = message(failure)
  } finally {
    order.busy = false
  }
}

async function addToOrder(product) {
  const order = active.value
  if (!order || order.busy) return
  order.busy = true
  order.error = ''
  try {
    const stock = await value(getProductStock(props.token, product.spuId, order.shop.warehouseId))
    const skuId = stock.skuId.split(',').find(sku => order.shop.supportedSkus.includes(sku))
    if (!skuId || stock.available < 1) throw new Error('凑单商品库存不足')
    const items = [...order.items, { skuId, qty: 1 }]
    const { lng, lat } = order.location
    const quote = await value(precheckOrder(props.token, { items, lng, lat }))
    if (quote.warehouseId !== order.shop.warehouseId) throw new Error('配送仓已变化，请重新选择位置')
    const topup = await value(topupSuggest(props.token, { items, warehouseId: order.shop.warehouseId }))
    order.items = items
    order.quote = quote
    order.topup = topup
  } catch (failure) {
    order.error = message(failure)
  } finally {
    order.busy = false
  }
}

async function checkout() {
  const order = active.value
  if (!order?.quote || order.busy) return
  const { lng, lat } = order.location
  const payload = { items: order.items, warehouseId: order.shop.warehouseId,
    address: { receiver: order.receiver.trim(), phone: order.phone.trim(), detail: order.detail.trim(),
      location: { lng, lat } } }
  if (order.greeting.trim()) payload.greetingCard = order.greeting
  if (JSON.stringify(payload) !== order.payload) {
    order.key = crypto.randomUUID()
    order.payload = JSON.stringify(payload)
  }
  order.busy = true
  order.error = ''
  try {
    if (payload.greetingCard && order.savedGreeting !== payload.greetingCard) {
      await value(submitGreetingCard(props.token, { content: payload.greetingCard }, crypto.randomUUID()))
      order.savedGreeting = payload.greetingCard
    }
    const result = await value(createOrder(props.token, payload, order.key))
    receipt.value = `待支付订单 ${result.orderNo}，应付 ¥${result.payAmount}`
    orderNumber.value = result.orderNo
    active.value = null
    watchOrder()
  } catch (failure) {
    order.error = message(failure)
  } finally {
    order.busy = false
  }
}
</script>

<template>
  <section class="storefront card">
    <h2>同城商城</h2>
    <div class="store-controls">
      <label>配送位置
        <select v-model.number="selected" :disabled="!token || active?.busy" @change="load(true, true)">
          <option v-if="device" :value="-1">当前位置</option>
          <option v-for="(location, index) in stores" :key="location.name" :value="index">{{ location.name }}</option>
        </select>
      </label>
      <button type="button" :disabled="!token || busy || active?.busy" @click="load(true, true)">加载商城</button>
      <button type="button" :disabled="!token || busy || active?.busy" @click="locate">使用当前位置</button>
      <span v-if="warehouse">{{ warehouse.warehouseName }} · {{ warehouse.etaText }}</span>
      <span v-if="!token">登录后查看配送范围</span>
    </div>
    <ul v-if="banners.length" class="store-banners" aria-label="商城活动">
      <li v-for="banner in banners" :key="banner.id">{{ banner.title }}</li>
    </ul>
    <form v-if="warehouse" class="store-controls" @submit.prevent="load(true)">
      <input v-model="keyword" aria-label="搜索商品" placeholder="商品名、编号或货架码">
      <button :disabled="busy || active?.busy">搜索</button>
    </form>
    <p v-if="error" role="alert">{{ error }}</p>
    <p v-if="receipt" role="status">{{ receipt }}</p>
    <form v-if="token" class="store-controls" @submit.prevent="watchOrder">
      <input v-model="orderNumber" required aria-label="查询订单号" placeholder="输入订单号查看履约">
      <button>跟踪订单</button>
    </form>
    <p v-if="trackError" role="alert">{{ trackError }}</p>
    <section v-if="fulfillment" aria-label="配送进度">
      <p>{{ fulfillment.statusText || fulfillment.status }}<span v-if="liveTrack && secondsLeft"> · 预计还需 {{ Math.floor(secondsLeft / 60) }} 分 {{ secondsLeft % 60 }} 秒</span></p>
      <p v-if="liveTrack?.rider?.name">{{ liveTrack.rider.name }} {{ liveTrack.rider.phoneMasked }}</p>
      <ol v-if="liveTrack?.track?.length">
        <li v-for="(point, index) in liveTrack.track.slice(-5)" :key="index">{{ point.at }} · {{ point.lng }}, {{ point.lat }}</li>
      </ol>
      <button v-if="fulfillment.status === 'DELIVERING'" type="button" @click="receiveOrder">确认签收</button>
    </section>
    <div class="store-grid">
      <article v-for="product in products" :key="product.spuId">
        <h3>{{ product.title }}</h3>
        <p>¥{{ product.price }}</p>
        <button :disabled="product.stockStatus === 'OUT_OF_STOCK'" @click="open(product)">下单</button>
      </article>
    </div>
    <p v-if="warehouse && !busy && !error && !products.length">当前仓暂无匹配商品</p>
    <button v-if="more" :disabled="busy" @click="load()">加载更多</button>
    <div v-if="active" class="store-overlay" @click.self="!active.busy && (active = null)">
      <form class="store-sheet" role="dialog" aria-modal="true" aria-label="确认订单" @submit.prevent="checkout">
        <header>
          <h3>{{ active.product.title }}</h3>
          <button type="button" :disabled="active.busy" @click="active = null">关闭</button>
        </header>
        <p>{{ active.shop.warehouseName }} · {{ active.items?.length || 1 }} 件</p>
        <ul v-if="active.bundle.length" aria-label="礼盒明细">
          <li v-for="(item, index) in active.bundle" :key="index">{{ item.name }} × {{ item.qty }}</li>
        </ul>
        <p v-if="active.quote">商品 ¥{{ active.quote.amount }} · 运费 ¥{{ active.quote.deliveryFee }} · 应付 ¥{{ active.quote.payAmount }}</p>
        <div v-if="active.topup && !active.topup.freeDelivery">
          <p>再购 ¥{{ active.topup.gapAmount }} 免配送费</p>
          <button v-for="suggestion in active.topup.suggestions" :key="suggestion.spuId"
            type="button" :disabled="active.busy" @click="addToOrder(suggestion)">加购 {{ suggestion.title }} ¥{{ suggestion.price }}</button>
        </div>
        <p v-if="active.error" role="alert">{{ active.error }}</p>
        <label>收货人<input v-model="active.receiver" required maxlength="40"></label>
        <label>手机号<input v-model="active.phone" type="tel" required pattern="1[3-9][0-9]{9}"></label>
        <label>详细地址<input v-model="active.detail" required maxlength="200"></label>
        <label v-if="active.supportCard">手写贺卡（{{ [...active.greeting].length }}/20）
          <textarea v-model="active.greeting" rows="2"></textarea>
        </label>
        <button :disabled="active.busy || !active.quote || [...active.greeting].length > 20">提交待支付订单</button>
      </form>
    </div>
  </section>
</template>

<style scoped>
.storefront { grid-column: 1 / -1; }
.store-controls { display: flex; flex-wrap: wrap; align-items: center; gap: .75rem; margin-block: .75rem; }
.store-banners { padding: .75rem 1.75rem; background: #eef5ff; color: #182c49; border-radius: .5rem; }
.store-grid { columns: 2 14rem; gap: .75rem; margin-block: .75rem; }
.store-grid article { break-inside: avoid; padding: .75rem; margin-bottom: .75rem; border: 1px solid #98aac0; border-radius: .5rem; }
.store-grid h3 { margin: 0; }
.store-overlay { position: fixed; z-index: 30; inset: 0; background: #14223699; display: grid; align-items: end; justify-items: center; }
.store-sheet { width: min(100%, 38rem); max-height: 65vh; overflow: auto; padding: 1rem; background: #fff; color: #182438; border-radius: 1rem 1rem 0 0; }
.store-sheet header { display: flex; justify-content: space-between; gap: .5rem; }
.store-sheet label { display: grid; gap: .25rem; margin-block: .5rem; }
</style>
