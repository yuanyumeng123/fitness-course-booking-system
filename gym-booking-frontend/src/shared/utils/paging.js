/**
 * 分页拉取全量记录的工具。
 *
 * 背景：后端接口普遍按分页返回，前端"下拉选择 / 名称解析 / 本地筛选"
 * 等场景需要完整数据，仅取首页固定条数（如 50 条）会在数据增多后截断。
 * 此工具按 total 自动翻页取全，数据量小（毕设规模）时仅多一次请求。
 */

/**
 * 拉取全量分页记录
 *
 * @param {Function} fetcher 分页请求函数，签名 (params) => Promise<Result<PageResult<T>>>
 * @param {Object}   extra   额外的固定查询参数（如 status、keyword）
 * @param {number}   pageSize 每页条数，默认 100
 * @returns {Promise<T[]>} 全部记录
 */
export async function fetchAllRecords(fetcher, extra = {}, pageSize = 100) {
  const all = []
  let pageNum = 1
  for (;;) {
    const res = await fetcher({ ...extra, pageNum, pageSize })
    const records = res.data?.records || []
    all.push(...records)
    const total = res.data?.total ?? all.length
    if (records.length === 0 || all.length >= total) {
      return all
    }
    pageNum++
  }
}
