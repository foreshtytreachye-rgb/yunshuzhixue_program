/** 读取浏览器本地图片。 */
function loadImage(file: File): Promise<HTMLImageElement> {
  return new Promise((resolve, reject) => {
    const objectUrl = URL.createObjectURL(file)
    const image = new Image()
    image.onload = () => {
      URL.revokeObjectURL(objectUrl)
      resolve(image)
    }
    image.onerror = () => {
      URL.revokeObjectURL(objectUrl)
      reject(new Error('图片读取失败'))
    }
    image.src = objectUrl
  })
}

/**
 * 居中裁剪为正方形并压缩为 JPEG（默认 200×200）。
 * 服务端不裁剪，P-M05 上传前由前端完成（D4-23 增补⑨）。
 */
export async function cropSquareJpeg(file: File, size = 200, quality = 0.9): Promise<Blob> {
  const image = await loadImage(file)
  const side = Math.min(image.naturalWidth, image.naturalHeight)
  if (side <= 0) {
    throw new Error('图片读取失败')
  }
  const sourceX = (image.naturalWidth - side) / 2
  const sourceY = (image.naturalHeight - side) / 2

  const canvas = document.createElement('canvas')
  canvas.width = size
  canvas.height = size
  const context = canvas.getContext('2d')
  if (!context) {
    throw new Error('图片处理失败')
  }
  context.drawImage(image, sourceX, sourceY, side, side, 0, 0, size, size)

  return new Promise((resolve, reject) => {
    canvas.toBlob(
      (blob) => {
        if (blob) resolve(blob)
        else reject(new Error('图片处理失败'))
      },
      'image/jpeg',
      quality
    )
  })
}
