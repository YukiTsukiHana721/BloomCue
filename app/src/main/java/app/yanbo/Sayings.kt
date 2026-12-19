package app.yanbo

data class Saying(val chinese:String,val english:String?,val source:String){
 val original=english?.takeIf{it.isNotBlank()}?:chinese
 val translation=chinese.takeIf{!english.isNullOrBlank()}
}

// Editions and links are listed in QUOTES.md.
val sayings=listOf(
 Saying("一只小白蝶翩翩绕着她飞，终于落在了叶子上。","A graceful little white butterfly constantly fluttered round her, and at last alighted on the leaf.","安徒生《拇指姑娘》"),
 Saying("小星星轻轻一吹，窗子就开了。","The window was blown open by the breathing of the little stars.","詹姆斯·巴里《彼得·潘》"),
 Saying("皎月听见了歌声，竟忘了黎明，迟迟留在天上。","The white Moon heard it, and she forgot the dawn, and lingered on in the sky.","王尔德《夜莺与玫瑰》"),
 Saying("雾踮着小猫的脚，走来了。","The fog comes on little cat feet.","桑德堡《雾》"),
 Saying("我真高兴，自己活在一个有十月的世界里。","I’m so glad I live in a world where there are Octobers.","蒙哥马利《绿山墙的安妮》"),
 Saying("我每天把纸船一只只放进溪流，任它们漂去。","Day by day I float my paper boats one by one down the running stream.","泰戈尔《纸船》"),
 Saying("原是大地的泪水，让她的笑容常开。","It is the tears of the earth that keep her smiles in bloom.","泰戈尔《飞鸟集》"),
 Saying("夏日的飞鸟来我窗前歌唱，又飞走了。","Stray birds of summer come to my window to sing and fly away.","泰戈尔《飞鸟集》"),
 Saying("树林幽暗，深邃，又那么美。","The woods are lovely, dark and deep.","弗罗斯特《雪夜林边小驻》"),
 Saying("初生的绿是金色的，也是最难留住的颜色。","Nature’s first green is gold, her hardest hue to hold.","弗罗斯特《金色难留》"),
 Saying("我去去就回来。你也一起来吧。","I sha’n’t be gone long.—You come too.","弗罗斯特《牧场》"),
 Saying("一片金黄的树林里，岔出了两条小路。","Two roads diverged in a yellow wood.","弗罗斯特《未选择的路》"),
 Saying("一粒沙里看见世界，一朵野花里看见天堂。","To see a World in a Grain of Sand and a Heaven in a Wild Flower.","布莱克《天真的预言》"),
 Saying("你眼中的火，曾在哪片深海或远天燃烧？","In what distant deeps or skies burnt the fire of thine eyes?","布莱克《老虎》"),
 Saying("希望是有羽翼的小鸟，栖息在灵魂深处。","Hope is the thing with feathers that perches in the soul.","狄金森《希望是有羽翼之物》"),
 Saying("若梦想死去，生命便是一只折翼的鸟，再也不能飞翔。","For if dreams die, life is a broken-winged bird that cannot fly.","休斯《梦想》"),
 Saying("我只求一艘高桅船，和一颗为它引路的星。","And all I ask is a tall ship and a star to steer her by.","梅斯菲尔德《海之恋》"),
 Saying("我像一朵孤云，飘过高山与低谷。","I wandered lonely as a Cloud that floats on high o’er Vales and Hills.","华兹华斯《水仙》"),
 Saying("那里的午夜闪着微光，正午泛着紫霞。","There midnight’s all a glimmer, and noon a purple glow.","叶芝《茵尼斯弗利岛》"),
 Saying("唯有一人，爱你那颗朝圣的灵魂。","But one man loved the pilgrim soul in you.","叶芝《当你老了》"),
 Saying("她走来，像无云的夜，满天都是星光。","She walks in beauty, like the night of cloudless climes and starry skies.","拜伦《她走在美里》"),
 Saying("我能否将你比作夏日？","Shall I compare thee to a summer’s day?","莎士比亚《十四行诗》第十八首"),
 Saying("美的事物，是永恒的欢喜。","A thing of beauty is a joy for ever.","济慈《恩底弥翁》"),
 Saying("雾气与果实一同成熟的季节，秋与暖阳最是相知。","Season of mists and mellow fruitfulness, close bosom-friend of the maturing sun.","济慈《秋颂》"),
 Saying("冬天来了，春天还会远吗？","If Winter comes, can Spring be far behind?","雪莱《西风颂》"),
 Saying("我们所见的一切，连同我们自身，都只是一场梦中梦。","All that we see or seem is but a dream within a dream.","爱伦·坡《梦中梦》"),
 Saying("那天下午，整个世界仿佛一心要为一个男孩变得明媚而温柔。","That afternoon the whole world seemed to devote itself to being perfect and radiantly beautiful and kind to one boy.","伯内特《秘密花园》"),
 Saying("她忘了身在何处，倒在罂粟花丛里，沉沉睡去。","She forgot where she was and fell among the poppies, fast asleep.","鲍姆《绿野仙踪》"),
 Saying("我是自己命运的主人，也是自己灵魂的船长。","I am the master of my fate: I am the captain of my soul.","亨利《不可征服》"),
 Saying("我化作空气离去，向远行的太阳摇动白发。","I depart as air, I shake my white locks at the runaway sun.","惠特曼《自我之歌》"),
 Saying("行到水穷处，坐看云起时。",null,"王维《终南别业》"),
 Saying("明月松间照，清泉石上流。",null,"王维《山居秋暝》"),
 Saying("星垂平野阔，月涌大江流。",null,"杜甫《旅夜书怀》"),
 Saying("醉后不知天在水，满船清梦压星河。",null,"唐珙《题龙阳县青草湖》"),
 Saying("疏影横斜水清浅，暗香浮动月黄昏。",null,"林逋《山园小梅》"),
 Saying("小楼一夜听春雨，深巷明朝卖杏花。",null,"陆游《临安春雨初霁》")
)

fun nextSaying(last:String):Saying=sayings.filterNot{it.original==last}.random()
