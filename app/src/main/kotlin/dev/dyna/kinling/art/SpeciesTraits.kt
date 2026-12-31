package dev.dyna.kinling.art

import dev.dyna.kinling.net.*
import dev.dyna.kinling.ui.theme.Pigment as P

data class Portrait(
    val species: Species = Species.panda,
    val coat: Coat = Coat.classic,
    val stage: Stage = Stage.toddler,
    val mood: Mood = Mood.happy,
    val pose: Pose = Pose.idle,
    val accessory: Accessory = Accessory.none,
    val xp: Int = 0,
)

fun KidSummary.portrait() =
    Portrait(
        species,
        coat,
        stage,
        mood,
        if (isSleeping) Pose.sleep else pose,
        equippedAccessory,
        growthXp,
    )

fun WidgetSnapshot.portrait() =
    Portrait(species, coat, stage, mood, if (isSleeping) Pose.sleep else pose, equippedAccessory)

internal class SpeciesTraits(val kid: Portrait) {
    val species = kid.species
    val stage = kid.stage
    val face =
        when (species) {
            Species.panda -> P.icing
            Species.red_panda -> P.vermilion
            Species.fox -> P.apricot
            Species.bunny -> P.milk
            Species.bear -> P.caramel
            Species.kitten -> P.toast
            Species.puppy -> P.milk
            Species.penguin -> P.slate
            Species.otter -> P.caramel
            Species.froglet -> P.grass
        }.let { if (kid.coat == Coat.classic) it else tint(it, P.coat[kid.coat.ordinal], .79f) }
    val dark =
        when (species) {
            Species.panda -> P.graphite
            Species.penguin -> P.night
            Species.froglet -> P.moss
            Species.kitten -> P.caramel
            Species.puppy -> P.caramel
            Species.bunny -> P.toast
            else -> P.crust
        }.let { if (kid.coat == Coat.classic) it else tint(it, P.trim[kid.coat.ordinal], .72f) }
    val fur = wash(tint(face, P.icing, .24f), tint(face, P.crust, .14f), -70f, 76f)
    val velvet = wash(tint(dark, P.icing, .16f), dark, -22f, 50f)
    val fleece = wash(P.icing, P.milk, -25f, 73f)
    val chin =
        when (stage) {
            Stage.egg -> 0f
            Stage.baby -> 184f
            Stage.toddler -> 157f
            Stage.little_kid -> 145f
            Stage.big_kid -> 128f
        }
    val scale =
        when (stage) {
            Stage.baby -> 1.1f
            Stage.big_kid -> .84f
            Stage.little_kid -> .94f
            else -> 1f
        }
}
