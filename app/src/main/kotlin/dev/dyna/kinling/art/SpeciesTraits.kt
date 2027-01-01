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

/** For a small picture in the middle of a page, which has no ceiling to hang a perch from. */
internal fun Portrait.awake() = if (pose == Pose.sleep) copy(pose = Pose.idle) else this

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
            Species.bat -> tint(P.dusk, P.plum, .34f)
            Species.chinchilla -> tint(P.slate, P.icing, .59f)
            Species.snake -> tint(P.dew, P.lime, .42f)
        }.let { if (kid.coat == Coat.classic) it else tint(it, P.coat[kid.coat.ordinal], .79f) }
    val dark =
        when (species) {
            Species.panda -> P.graphite
            Species.penguin -> P.night
            Species.froglet -> P.moss
            Species.kitten -> P.caramel
            Species.puppy -> P.caramel
            Species.bunny -> P.toast
            Species.bat -> P.plum
            Species.chinchilla -> tint(P.slate, P.plum, .22f)
            Species.snake -> P.lake
            else -> P.crust
        }.let { if (kid.coat == Coat.classic) it else tint(it, P.trim[kid.coat.ordinal], .72f) }
    // Cool coats go muddy under a brown shadow, so they lean toward their own darker tone.
    private val shade = if (species.ordinal >= Species.bat.ordinal) tint(dark, P.dusk, .3f) else P.crust
    val fur = wash(tint(face, P.icing, .24f), tint(face, shade, .14f), -70f, 76f)
    /** The same light on a body that lies down, from its back to the floor. */
    val pelt = wash(tint(face, P.icing, .24f), tint(face, shade, .16f), 208f, 306f)
    /** A lid is the colour of the fur around the eye, a little lighter. */
    val lid = if (species == Species.panda) dark else if (species == Species.bat || species == Species.penguin) tint(face, P.milk, .86f) else tint(tint(face, P.icing, .16f), shade, .05f)
    val velvet = wash(tint(dark, P.icing, .16f), dark, -22f, 50f)
    val fleece = wash(P.icing, P.milk, -25f, 73f)

    // Softer companions of face and dark, for the species that wear more than two tones.
    val mask = if (species == Species.snake) P.milk else tint(face, P.milk, .8f)
    val glow = wash(tint(mask, P.icing, .3f), mask, -30f, 70f)
    val lining = tint(P.pink, face, if (species == Species.chinchilla) .3f else .34f)
    val crease = tint(lining, dark, .3f)
    val smudge = wash(fade(dark, 0), fade(dark, 85), -72f, -34f)
    val membrane = tint(tint(dark, P.berry, .34f), P.icing, .16f)
    val fluff = wash(tint(face, P.icing, .6f), tint(face, P.icing, .2f), -104f, -66f)
    val marking = tint(face, dark, .55f)
    val scales = wash(tint(face, P.icing, .2f), tint(face, dark, .26f), 205f, 312f)
    val coils = Coils(stage)
    /** A long tail brought round to the front, from the middle of a lap. */
    val armful = ribbon(74f, 22f, 15f, 50f, 19f, 24f, 18f, 7f, 28f, -14f, -9f, 25f, -37f, -29f, 16f, -45f, -47f, 5f)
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
