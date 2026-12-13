
object Avatars {
    class Item(
        val id: String,
        val name: String,
        val emoji: String,
        val imageBase: String? = null
    )

    val all = listOf(
        Item("bear1", "Кристальный мишка", "🐻", "bear1"),
        Item("unicorn", "Кристальный единорог", "🦄", "unicorn"),
        Item("panda", "Панда", "🐼"),
        Item("fox", "Лисёнок", "🦊"),
        Item("cat", "Котик", "🐱"),
        Item("robot", "Робот", "🤖")
    )

    fun byId(id: String?): Item = all.firstOrNull { it.id == id } ?: all[0]
}
