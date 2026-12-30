package app.yanbo

data class Dish(val name:String,val sheet:Int,val tile:Int){
 fun region(width:Int,height:Int):IntArray{
  require(width>0&&height>0)
  val x=tile%5
  val y=tile/5
  val edges=columnEdges[sheet][y]
  val left=when{sheet==5&&tile==7->565;x==0->0;else->edges[x-1]}
  val right=when{sheet==5&&tile==6->588;x==4->width;else->edges[x]}
  val rows=rowEdges[sheet]
  val x0=left.coerceIn(0,width-1)
  val y0=(if(y==0)0 else rows[y-1]).coerceIn(0,height-1)
  return intArrayOf(x0,y0,right.coerceIn(x0+1,width),
   (if(y==3)height else rows[y]).coerceIn(y0+1,height))
 }
}

// White-space boundaries measured independently for each illustrated row.
private val columnEdges=listOf(
 listOf(intArrayOf(280,560,841,1119),intArrayOf(279,560,838,1114),intArrayOf(278,560,841,1116),intArrayOf(279,555,833,1115)),
 listOf(intArrayOf(289,560,841,1114),intArrayOf(282,560,841,1110),intArrayOf(281,563,833,1111),intArrayOf(282,557,836,1115)),
 listOf(intArrayOf(281,559,841,1118),intArrayOf(281,560,837,1118),intArrayOf(280,560,839,1116),intArrayOf(281,560,836,1116)),
 listOf(intArrayOf(287,563,838,1112),intArrayOf(290,562,837,1110),intArrayOf(286,564,836,1109),intArrayOf(284,563,833,1111)),
 listOf(intArrayOf(280,560,841,1121),intArrayOf(280,560,840,1121),intArrayOf(280,560,840,1121),intArrayOf(280,560,840,1121)),
 listOf(intArrayOf(285,565,839,1116),intArrayOf(289,570,835,1115),intArrayOf(289,560,833,1117),intArrayOf(285,561,830,1111))
)
private val rowEdges=List(6){intArrayOf(280,if(it==0)562 else 561,841)}

private val sheets=listOf(
 """
豆浆油条 叉烧包 煎饼果子 鲜虾烧麦 小米粥
鸡蛋三明治 鲜虾肠粉 葱油饼 皮蛋瘦肉粥 汤包
茶叶蛋 牛肉粉 鸡蛋灌饼 红豆包 紫米饭团
生煎包 豆腐脑 肉夹馍 鲜肉馄饨 南瓜饼
 """,
 """
牛角包 水果燕麦碗 蓝莓麦芬 火腿芝士贝果 牛油果吐司
鸡蛋卷 玉米红薯拼盘 肉松面包 草莓酸奶杯 葡式蛋挞
红枣八宝粥 蛋炒河粉 芝麻糊 鲜肉粽子 热干面
萝卜糕 鸡丝粥 奶黄流沙包 紫薯馒头 鸡蛋汉堡
 """,
 """
黄焖鸡米饭 麻辣香锅 隆江猪脚饭 重庆小面 兰州牛肉拉面
宫保鸡丁盖饭 韩式石锅拌饭 番茄炒蛋盖饭 台式卤肉饭 咖喱猪排饭
红烧牛肉面 酸菜鱼 水煮肉片 肉末茄子饭 广式烧鸭饭
麻婆豆腐饭 豉汁排骨饭 菠萝炒饭 鲜虾云吞面 照烧鸡腿饭
 """,
 """
牛肉芝士汉堡 意式肉酱面 夏威夷披萨 鸡胸肉沙拉 烧烤鸡翅
三文鱼寿司 韩式炸鸡 韩式冷面 日式豚骨拉面 天妇罗盖饭
土耳其烤肉卷 泰式炒河粉 越南牛肉粉 墨西哥玉米塔可 黑椒牛排
鳗鱼饭 海鲜焗饭 冬阴功汤 金枪鱼饭团 香煎三文鱼
 """,
 """
韭菜水饺 扬州炒饭 过桥米线 麻辣烫 番茄鸡蛋面
三鲜砂锅粥 铁板炒粉 长沙臭豆腐 螺蛳粉 羊肉泡馍
锅贴 酸辣粉 武汉豆皮 桂林米粉 北京炸酱面
刀削面 油泼面 西安凉皮 四川担担面 铁板鱿鱼
 """,
 """
烤冷面 蛋包饭 奶油蘑菇意面 日式咖喱乌冬面 鲜虾披萨
潮汕牛肉火锅 烤鱼 烤羊肉串 蒜蓉扇贝 小龙虾
广式腊味煲仔饭 虾仁炒饭 紫菜包饭 韩式部队锅 清蒸鲈鱼
莲藕排骨汤 糖醋里脊 板栗烧鸡 回锅肉 西兰花炒虾仁
 """
)

val dishes=sheets.mapIndexed{sheet,names->
 names.trim().split(Regex("\\s+")).mapIndexed{tile,name->Dish(name,sheet,tile)}
}.chunked(2).map{it.flatten()}
