package org.tabletennis.arena

internal enum class PlayerAchievement(val title: String, val description: String) {
    UPSET("以下犯上", "任意一场比赛开球网分数低者胜开球网分数高者"),
    UPSET_LOSS("西楚霸王", "任意一场比赛开球网高者负开球网分数低者"),
    THREE_LOSSES("手感不好", "连续三场比赛全负"),
    ELEVEN_ONE_WIN("留个面儿", "任意一小局出现11:1分数 胜者获得此成就"),
    ELEVEN_ONE_LOSS("君子报仇十年不晚", "任意一小局出现11:1分数 败者获得此成就"),
    RIVALRY_LOSSES("天选对头", "和同一位球员连续三场比赛全负"),
    RIVALRY_WINS("压你一头", "和同一位球员连续三场比赛全胜"),
    SHUTOUT_WIN("零封", "当任意一小局比赛打出11:0时 胜者获得此成就"),
    SHUTOUT_LOSS("光头", "当任意一小局比赛打出11:0时 负者获得此成就"),
    THREE_WINS("手感火热", "连续三场比赛全胜"),
    SERVICE_FAULT("发球违例", "发球在一场比赛中被判一次及以上发球违例"),
    FIVE_LOSSES("啥玩意儿", "连续五场比赛全负"),
    WEEKLY_LOSSES("再接再厉", "单周输球超过 5 场。"),
    KAIQIU_1800("突破 1800", "开球网积分突破 1800 分。")
}

internal data class RatedPlayer(val id: String, val points: Int)

internal data class SinglesRatings(val a: RatedPlayer, val b: RatedPlayer)

internal fun upsetRecipient(
    mode: String,
    status: String,
    finishType: String,
    resultFinal: Boolean,
    winner: String,
    ratings: SinglesRatings?
): String? {
    if (mode != "SINGLE" || status != "FINISHED" || finishType == "CANCELLED" || !resultFinal || ratings == null) return null
    if (ratings.a.id == ratings.b.id) return null
    return when {
        winner == "A" && ratings.a.points < ratings.b.points -> ratings.a.id
        winner == "B" && ratings.b.points < ratings.a.points -> ratings.b.id
        else -> null
    }
}
