class InputError extends Error {
  constructor(status, message) {
    super(message)
    this.status = status
  }
}

function check(ok, message, status = 400) {
  if (!ok) throw new InputError(status, message)
}

function fields(data, allowed) {
  check(data && typeof data === 'object' && !Array.isArray(data) &&
    Object.keys(data).length && Object.keys(data).every(k => allowed.includes(k)), 'Trường dữ liệu không hợp lệ.')
}

function text(value, label, limit, optional = false) {
  if (optional && (value === null || value === undefined || value === '')) return null
  check(typeof value === 'string' && value.trim() && value.length <= limit && !/[\x00-\x1f\x7f]/.test(value),
    label + ' không được để trống và tối đa ' + limit + ' ký tự.')
  return value.trim()
}

function email(value) {
  const result = text(value, 'Email', 254).toLowerCase()
  check(/^[a-z0-9_+.%'-]+@[a-z0-9-]+(?:\.[a-z0-9-]+)*\.[a-z]{2,}$/.test(result) &&
    !result.includes('..') && !result.startsWith('.') && !result.includes('.@') &&
    result.split('@')[1].split('.').every(part => !part.startsWith('-') && !part.endsWith('-')), 'Email không hợp lệ.')
  return result
}

function phone(value, optional = false) {
  const result = text(value, 'Số điện thoại', 24, optional)
  if (!result) return null
  const digits = result.replace(/[ -]/g, '')
  check(/^(?:0|\+84)[1-9]\d{8,9}$/.test(digits), 'Số điện thoại Việt Nam không hợp lệ.')
  return digits
}

function image(value) {
  const url = text(value, 'Đường dẫn ảnh', 2048, true)
  if (!url) return null
  check(URL.canParse(url) && new URL(url).protocol === 'https:' && !new URL(url).username &&
    !new URL(url).password, 'Đường dẫn ảnh phải dùng HTTPS.')
  return url
}

module.exports = { InputError, check, fields, text, email, phone, image }
