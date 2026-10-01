package com.finstream.shared.model

internal fun normalizeActorName(name: String): String =
    name.trim()
        .lowercase()
        .replace(".", "")
        .replace(",", "")
        .replace(Regex("\\s+"), " ")

private val STELLAR_CAST_ACTOR_NAMES: Set<String> = setOf(
    "tom hanks",
    "leonardo dicaprio",
    "brad pitt",
    "denzel washington",
    "morgan freeman",
    "robert downey jr",
    "johnny depp",
    "will smith",
    "tom cruise",
    "samuel l jackson",
    "meryl streep",
    "scarlett johansson",
    "jennifer lawrence",
    "angelina jolie",
    "natalie portman",
    "emma stone",
    "cate blanchett",
    "sandra bullock",
    "julia roberts",
    "nicole kidman",
    "charlize theron",
    "zendaya",
    "christian bale",
    "matt damon",
    "george clooney",
    "ryan gosling",
    "hugh jackman",
    "chris evans",
    "chris hemsworth",
    "robert de niro",
    "al pacino",
    "anthony hopkins",
    "harrison ford",
    "keanu reeves",
    "dwayne johnson",
    "timothée chalamet",
    "timothee chalamet",
).map { normalizeActorName(it) }.toSet()

fun MediaItem.hasStellarCast(): Boolean =
    people.any { person ->
        person.type.equals("Actor", ignoreCase = true) &&
            normalizeActorName(person.name) in STELLAR_CAST_ACTOR_NAMES
    }
