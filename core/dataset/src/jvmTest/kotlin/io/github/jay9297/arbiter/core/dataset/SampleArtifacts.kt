package io.github.jay9297.arbiter.core.dataset

/** Small in-memory sample of every artifact type, used by the round-trip specs. */
object SampleArtifacts {

    val manifest = DatasetManifest(
        gamePatch = "0.3.0",
        generatedAt = "2026-07-03T12:00:00Z",
        artifacts = listOf(
            ArtifactRef(ArtifactKind.TREE, "tree.json", "ab".repeat(32), 1024),
            ArtifactRef(ArtifactKind.STATS_CATALOG, "stats-catalog.json", "cd".repeat(32), 512),
        ),
    )

    val tree = TreeArtifact(
        nodes = listOf(
            TreeNode(id = 44683, kind = TreeNodeKind.CLASS_START, name = "Monk", x = 0.0, y = 0.0),
            TreeNode(
                id = 17248,
                kind = TreeNodeKind.NORMAL,
                name = "Evasion",
                stats = listOf(StatValue(StatId("base_evasion_rating"), listOf(15.0))),
                x = 120.0,
                y = -80.0,
            ),
            TreeNode(
                id = 61355,
                kind = TreeNodeKind.KEYSTONE,
                name = "Acrobatics",
                stats = listOf(StatValue(StatId("keystone_acrobatics"))),
                x = 380.0,
                y = -200.0,
                ascendancyId = null,
            ),
        ),
        edges = listOf(TreeEdge(44683, 17248), TreeEdge(17248, 61355)),
    )

    val statsCatalog = StatsCatalogArtifact(
        stats = listOf(
            StatDefinition(StatId("base_maximum_life"), "+{0} to maximum Life"),
            StatDefinition(StatId("local_physical_damage_+%"), "{0}% increased Physical Damage", isLocal = true),
            StatDefinition(StatId("keystone_acrobatics"), displayText = null),
        ),
    )

    val mods = ModsArtifact(
        mods = listOf(
            ModDefinition(
                id = "IncreasedLife1",
                domain = "item",
                generationType = "prefix",
                requiredLevel = 1,
                stats = listOf(StatRange(StatId("base_maximum_life"), 10.0, 19.0)),
                spawnWeights = listOf(SpawnWeight("body_armour", 1000), SpawnWeight("weapon", 0)),
            ),
        ),
    )

    val gems = GemsArtifact(
        gems = listOf(
            GemDefinition(
                id = "Metadata/Items/Gems/SkillGemFireball",
                name = "Fireball",
                tags = listOf("spell", "projectile", "fire"),
                levels = listOf(
                    GemLevelStats(
                        level = 1,
                        requiredCharacterLevel = 1,
                        stats = listOf(StatValue(StatId("spell_minimum_base_fire_damage"), listOf(6.0))),
                    ),
                ),
            ),
        ),
    )

    val itemBases = ItemBasesArtifact(
        itemBases = listOf(
            ItemBaseDefinition(
                id = "Metadata/Items/Weapons/OneHandWeapons/Maces/Mace1",
                name = "Wooden Club",
                itemClass = "One Hand Mace",
                dropLevel = 1,
                tags = listOf("weapon", "mace"),
                implicitModIds = listOf("MaceImplicitStun1"),
                properties = mapOf("physical_damage_min" to 5.0, "physical_damage_max" to 8.0),
            ),
        ),
    )
}
