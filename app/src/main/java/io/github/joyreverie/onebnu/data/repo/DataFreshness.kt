package io.github.joyreverie.onebnu.data.repo

/**
 * 当前展示结果的实际获取时间；缓存回退不能把旧数据标成刚刚同步。
 * [answered]：虽然用的是快照，但教务这次答上来了（回了空表，为防瞬态空响应才留着旧的），不是没连上。
 */
data class DataFreshness(val savedAt: Long, val cached: Boolean, val answered: Boolean = !cached)
