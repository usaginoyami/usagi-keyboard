package com.usaginoyami.keyboard

data class EmojiCategory(val icon: String, val name: String, val emojis: List<String>)

/** Emojis por categoria (só os mais comuns e bem suportados, sem sequências com ZWJ). Kotlin puro. */
object EmojiData {

    private fun list(s: String): List<String> = s.split(' ').filter { it.isNotBlank() }.distinct()

    val categories: List<EmojiCategory> = listOf(
        EmojiCategory(
            "😀", "Carinhas",
            list(
                "😀 😃 😄 😁 😆 😅 😂 🤣 🥲 ☺️ 😊 😇 🙂 🙃 😉 😌 😍 🥰 😘 😗 😙 😚 😋 😛 😝 😜 🤪 🤨 🧐 🤓 😎 🥸 🤩 🥳 " +
                    "😏 😒 😞 😔 😟 😕 🙁 ☹️ 😣 😖 😫 😩 🥺 😢 😭 😤 😠 😡 🤬 🤯 😳 🥵 🥶 😱 😨 😰 😥 😓 🤗 🤔 🤭 🤫 🤥 " +
                    "😶 😐 😑 😬 🙄 😯 😦 😧 😮 😲 🥱 😴 🤤 😪 😵 🤐 🥴 🤢 🤮 🤧 😷 🤒 🤕 🤑 🤠 😈 👿 👹 👺 🤡 💩 👻 💀 ☠️ 👽 👾 🤖 🎃",
            ),
        ),
        EmojiCategory(
            "👋", "Gestos e pessoas",
            list(
                "👋 🤚 🖐️ ✋ 🖖 👌 🤌 🤏 ✌️ 🤞 🤟 🤘 🤙 👈 👉 👆 🖕 👇 ☝️ 👍 👎 ✊ 👊 🤛 🤜 👏 🙌 👐 🤲 🤝 🙏 ✍️ 💅 🤳 💪 " +
                    "🦾 🦵 🦶 👂 👃 🧠 🦷 🦴 👀 👁️ 👅 👄 💋 👶 🧒 👦 👧 🧑 👱 👨 👩 🧔 🧓 👴 👵 🙍 🙎 🙅 🙆 💁 🙋 🙇 🤦 🤷 " +
                    "👮 💂 👷 🤴 👸 👳 👲 🧕 🤵 👰 🤰 🤱 👼 🎅 🤶 🦸 🦹 🧙 🧚 🧛 🧜 🧝 🧞 🧟 💆 💇 🚶 🏃 💃 🕺 👯 🧖 🧗 🏄 🚣 🏊 🚴 🧘 🛀 🛌",
            ),
        ),
        EmojiCategory(
            "🐰", "Animais e natureza",
            list(
                "🐶 🐱 🐭 🐹 🐰 🦊 🐻 🐼 🐨 🐯 🦁 🐮 🐷 🐸 🐵 🙈 🙉 🙊 🐒 🐔 🐧 🐦 🐤 🐣 🐥 🦆 🦅 🦉 🦇 🐺 🐗 🐴 🦄 🐝 🐛 🦋 🐌 🐞 🐜 " +
                    "🐢 🐍 🦎 🦖 🦕 🐙 🦑 🦐 🦞 🦀 🐡 🐠 🐟 🐬 🐳 🐋 🦈 🐊 🐅 🐆 🦓 🦍 🐘 🦏 🐪 🐫 🦒 🦘 🐃 🐂 🐄 🐎 🐖 🐏 🐑 🐐 🦌 🐕 🐩 🐈 🐓 🦃 " +
                    "🦚 🦜 🦢 🐇 🦝 🦨 🦡 🦔 🐾 🐉 🐲 🌵 🎄 🌲 🌳 🌴 🌱 🌿 ☘️ 🍀 🍃 🍂 🍁 🍄 🌾 💐 🌷 🌹 🥀 🌺 🌸 🌼 🌻 " +
                    "🌞 🌝 🌛 🌜 🌚 🌕 🌖 🌗 🌘 🌑 🌒 🌓 🌔 🌙 🌎 🌍 🌏 💫 ⭐ 🌟 ✨ ⚡ ☄️ 💥 🔥 🌈 ☀️ ⛅ ☁️ ❄️ ☃️ ⛄ 💨 💧 💦 ☔ 🌊",
            ),
        ),
        EmojiCategory(
            "🍔", "Comida e bebida",
            list(
                "🍏 🍎 🍐 🍊 🍋 🍌 🍉 🍇 🍓 🍈 🍒 🍑 🥭 🍍 🥥 🥝 🍅 🍆 🥑 🥦 🥬 🥒 🌶️ 🌽 🥕 🧄 🧅 🥔 🍠 🥐 🥯 🍞 🥖 🥨 🧀 🥚 🍳 " +
                    "🧈 🥞 🧇 🥓 🥩 🍗 🍖 🌭 🍔 🍟 🍕 🥪 🥙 🧆 🌮 🌯 🥗 🥘 🍝 🍜 🍲 🍛 🍣 🍱 🥟 🍤 🍙 🍚 🍘 🍥 🥠 🍢 🍡 🍧 🍨 🍦 🥧 🧁 🍰 🎂 🍮 " +
                    "🍭 🍬 🍫 🍿 🍩 🍪 🌰 🥜 🍯 🥛 🍼 ☕ 🍵 🧃 🥤 🍶 🍺 🍻 🥂 🍷 🥃 🍸 🍹 🧉 🍾 🧊 🥄 🍴 🍽️ 🥣 🥡 🥢 🧂",
            ),
        ),
        EmojiCategory(
            "🎮", "Atividades e games",
            list(
                "🎮 🕹️ 👾 🎲 ♟️ 🧩 🎯 🎳 🎰 ⚽ 🏀 🏈 ⚾ 🥎 🎾 🏐 🏉 🥏 🎱 🏓 🏸 🏒 🏑 🥍 🏏 🥅 ⛳ 🏹 🎣 🥊 🥋 🎽 🛹 🛼 ⛸️ 🎿 " +
                    "🏆 🥇 🥈 🥉 🏅 🎖️ 🎫 🎟️ 🎪 🎭 🎨 🎬 🎤 🎧 🎼 🎹 🥁 🎷 🎺 🎸 🎻",
            ),
        ),
        EmojiCategory(
            "🚗", "Viagens e lugares",
            list(
                "🚗 🚕 🚙 🚌 🚎 🏎️ 🚓 🚑 🚒 🚐 🚚 🚛 🚜 🏍️ 🛵 🚲 🛴 🚨 🚔 🚍 🚘 🚖 🚡 🚠 🚟 🚃 🚋 🚞 🚝 🚄 🚅 🚈 🚂 🚆 🚇 🚊 🚉 " +
                    "✈️ 🛫 🛬 🚀 🛸 🚁 ⛵ 🚤 🛳️ ⛴️ 🚢 ⚓ ⛽ 🚧 🚦 🚥 🗺️ 🗿 🗽 🗼 🏰 🏯 🏟️ 🎡 🎢 🎠 ⛲ 🏖️ 🏝️ 🏜️ 🌋 ⛰️ 🏔️ 🗻 🏕️ ⛺ " +
                    "🏠 🏡 🏘️ 🏗️ 🏭 🏢 🏬 🏣 🏤 🏥 🏦 🏨 🏪 🏫 🏩 💒 🏛️ ⛪ 🕌 🛕 🕍 ⛩️",
            ),
        ),
        EmojiCategory(
            "💡", "Objetos",
            list(
                "⌚ 📱 📲 💻 ⌨️ 🖥️ 🖨️ 🖱️ 💽 💾 💿 📀 📼 📷 📸 📹 🎥 📽️ 🎞️ 📞 ☎️ 📺 📻 🎙️ 🎚️ 🎛️ 🧭 ⏱️ ⏲️ ⏰ 🕰️ ⌛ ⏳ 📡 🔋 🔌 💡 🔦 🕯️ " +
                    "💸 💵 💴 💶 💷 💰 💳 🧾 💎 ⚖️ 🧰 🔧 🔨 ⚒️ 🛠️ ⛏️ 🔩 ⚙️ 🧱 ⛓️ 🧲 💣 🧨 🔪 🗡️ ⚔️ 🛡️ 🔮 📿 🔭 🔬 💊 💉 🩹 🩺 🧬 🧪 🌡️ " +
                    "🧹 🧺 🧻 🚽 🚿 🛁 🧼 🧽 🔑 🗝️ 🚪 🛋️ 🛏️ 🧸 🖼️ 🛍️ 🛒 🎁 🎈 🎀 🎊 🎉 🏮 ✉️ 📩 📧 📦 🏷️ 📜 📄 📊 📈 📉 🗒️ 📆 📅 🗑️ " +
                    "📋 📁 📂 📰 📓 📕 📗 📘 📙 📚 📖 🔖 🔗 📎 📐 📏 📌 📍 ✂️ 🖊️ ✒️ 🖌️ 🖍️ 📝 ✏️ 🔍 🔎 🔏 🔐 🔒 🔓",
            ),
        ),
        EmojiCategory(
            "❤️", "Símbolos",
            list(
                "❤️ 🧡 💛 💚 💙 💜 🖤 🤍 🤎 💔 ❣️ 💕 💞 💓 💗 💖 💘 💝 💟 ☮️ ✝️ ☪️ 🕉️ ☸️ ✡️ ☯️ 🆔 ⚛️ ☢️ ☣️ 📴 📳 🆚 💮 🆘 ❌ ⭕ 🛑 ⛔ 📛 🚫 " +
                    "💯 💢 ♨️ 🔞 📵 ❗ ❕ ❓ ❔ ‼️ ⁉️ ⚠️ 🔱 ⚜️ ♻️ ✅ ❇️ ✳️ ❎ 🌐 💠 🌀 💤 🏧 ♿ 🅿️ ℹ️ 🆗 🆙 🆒 🆕 🆓 " +
                    "▶️ ⏸️ ⏹️ ⏺️ ⏭️ ⏮️ ⏩ ⏪ ◀️ 🔼 🔽 ➡️ ⬅️ ⬆️ ⬇️ ↗️ ↘️ ↙️ ↖️ ↕️ ↔️ 🔀 🔁 🔂 🔄 🎵 🎶 ➕ ➖ ➗ ✖️ ♾️ 💲 ™️ ©️ ®️ " +
                    "✔️ ☑️ 🔘 🔴 🟠 🟡 🟢 🔵 🟣 ⚫ ⚪ 🟤 🔺 🔻 🔸 🔹 🔶 🔷 🟥 🟧 🟨 🟩 🟦 🟪 ⬛ ⬜ 🟫 🔈 🔇 🔉 🔊 🔔 🔕 📣 📢 💬 💭 ♠️ ♣️ ♥️ ♦️ 🃏 🀄",
            ),
        ),
        EmojiCategory(
            "🏳️", "Bandeiras",
            list("🏳️ 🏴 🏁 🚩 🏳️‍🌈 🇧🇷 🇵🇹 🇦🇷 🇺🇾 🇨🇱 🇵🇪 🇨🇴 🇲🇽 🇺🇸 🇨🇦 🇬🇧 🇮🇪 🇫🇷 🇩🇪 🇮🇹 🇪🇸 🇯🇵 🇰🇷 🇨🇳 🇮🇳 🇦🇺 🇿🇦"),
        ),
    )
}

/** Lista de emojis recentes: o último usado vai pra frente, sem repetir. */
object RecentLogic {
    const val MAX = 32

    fun push(list: List<String>, emoji: String, max: Int = MAX): List<String> =
        (listOf(emoji) + list.filter { it != emoji }).take(max)

    fun encode(list: List<String>): String = list.joinToString(" ")

    fun decode(s: String): List<String> = s.split(' ').filter { it.isNotBlank() }
}
