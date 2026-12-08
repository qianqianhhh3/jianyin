package com.qian.jianyin

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.qian.jianyin.netease.NeteasePlaylistResult
import com.qian.jianyin.netease.api.NeteaseApiService

/**
 * 推荐页（发现）的数据层。
 *
 * 照 MeloX 发现页的取数：一排分类芯片，切一次分类拉一次对应接口
 * （[NeteaseApiService.getExplorePlaylists]），每个分类各留一份内存缓存，
 * 在分类之间来回切不重复打网易云；下拉刷新才强制重拉当前分类。
 *
 * @property category 当前选中的分类
 * @property items 当前分类下的歌单
 * @property loading 首次进入该分类、还没有内容时出骨架
 * @property error 拉失败的那句话；有缓存内容时不铺满屏幕，只在顶栏下面提示
 */
class RecommendViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        /** 一次取多少张：网格两列，60 张大约三屏多 */
        private const val ExploreLimit = 60
    }

    /** 分类顺序照 MeloX 的发现页，去掉本项目还没有的「播客」 */
    val categories = listOf(
        "推荐歌单", "排行榜", "精品歌单",
        "全部", "华语", "欧美", "流行", "摇滚", "民谣",
        "电子", "轻音乐", "影视原声", "ACG", "怀旧", "治愈", "粤语", "说唱", "古风"
    )

    var category by mutableStateOf(categories.first())
        private set

    var items by mutableStateOf<List<NeteasePlaylistResult>>(emptyList())
        private set

    var loading by mutableStateOf(false)
        private set

    var error by mutableStateOf<String?>(null)
        private set

    /** 分类 -> 歌单，切回来先铺缓存再静默刷新 */
    private val cache = mutableMapOf<String, List<NeteasePlaylistResult>>()

    /** 正在拉的那个分类，避免连点芯片时同一个分类并发两份请求 */
    private var inFlight: String? = null

    init {
        viewModelScope.launch { load(category) }
    }

    /** 点芯片：立刻换高亮，有缓存就当场铺上，然后后台拉一份新的 */
    fun select(next: String) {
        if (next == category) return
        category = next
        error = null
        val cached = cache[next].orEmpty()
        items = cached
        loading = cached.isEmpty()
        viewModelScope.launch { load(next) }
    }

    /** 顶栏那个刷新按钮：重拉当前分类 */
    fun refresh() {
        viewModelScope.launch { load(category) }
    }

    /**
     * 给下拉刷新用的挂起版：mochi 的刷新指示器要等这个函数返回才收回，
     * 所以不能丢进 viewModelScope 里就返回，得真的等网络落地。
     */
    suspend fun refreshAwait() = load(category)

    /**
     * 拉某一个分类。
     *
     * 有缓存时也照样拉一次（缓存只是先铺上去，不挡住新数据），
     * 这样从别的分类切回来、或者隔了很久再打开，看到的还是当下最热的那批。
     */
    private suspend fun load(target: String) {
        if (inFlight == target) return
        inFlight = target
        if (target == category) {
            loading = items.isEmpty()
            error = null
        }
        try {
            val fetched = withContext(Dispatchers.IO) {
                NeteaseApiService.getExplorePlaylists(target, ExploreLimit)
            }
            cache[target] = fetched
            if (target == category) {
                items = fetched
                error = null
            }
        } catch (e: Exception) {
            if (target == category) {
                // 缓存还在就继续用旧的，只用一行字提示这次没拉到
                error = e.message ?: "从网易云拉歌单失败"
            }
        } finally {
            if (target == category) loading = false
            if (inFlight == target) inFlight = null
        }
    }
}
