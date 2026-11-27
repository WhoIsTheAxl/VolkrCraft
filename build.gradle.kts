plugins {
    base
}

tasks.register("printModules") {
    doLast { println(subprojects.joinToString(", ") { it.path }) }
}
