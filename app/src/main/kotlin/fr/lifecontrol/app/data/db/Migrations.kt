package fr.lifecontrol.app.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import fr.lifecontrol.app.data.content.LEGACY_TEMPLATE_IDS

/**
 * v1 → v2 : le modèle « Grignotage » passe d'un suivi oui/non à un nombre de craquages par jour
 * (comme la cigarette : objectif zéro). Les habitudes déjà créées depuis ce modèle sont converties,
 * historique compris : « tenu » → 0, « craqué » → 1 (le nombre réel n'était pas connu).
 * Le schéma ne change pas.
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        val now = System.currentTimeMillis()
        val snacking = "SELECT id FROM habit WHERE template_id = 'snacking' AND tracking_mode = 'BINARY' AND direction = 'QUIT'"
        db.execSQL(
            """
            UPDATE entry SET
                quantity = CASE binary_value WHEN 1 THEN 0 ELSE 1 END,
                binary_value = NULL,
                updated_at = ?
            WHERE habit_id IN ($snacking) AND binary_value IS NOT NULL AND quantity IS NULL
            """.trimIndent(),
            arrayOf<Any>(now),
        )
        db.execSQL(
            """
            UPDATE habit SET tracking_mode = 'QUANTITY', unit = 'grignotages', step = 1, updated_at = ?
            WHERE id IN ($snacking)
            """.trimIndent(),
            arrayOf<Any>(now),
        )
    }
}

/** v2 → v4 directement : seule la table des cartes du jour est créée. */
val MIGRATION_2_4 = object : Migration(2, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(CARD_TABLE_SQL)
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_card_day` ON `card` (`day`)")
    }
}

/**
 * v3 → v4 : les cartes ne sont plus embarquées mais générées en direct (une par jour).
 * Les données de l'ancien paquet prégénéré (cartes obtenues, tirages) sont supprimées.
 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("DROP TABLE IF EXISTS `card_unlock`")
        db.execSQL("DROP TABLE IF EXISTS `card_roll`")
        db.execSQL(CARD_TABLE_SQL)
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_card_day` ON `card` (`day`)")
    }
}

internal const val CARD_TABLE_SQL = "CREATE TABLE IF NOT EXISTS `card` (`id` TEXT NOT NULL, `day` TEXT NOT NULL, " +
    "`source` TEXT NOT NULL, `rarity` TEXT NOT NULL, `success_rate` REAL NOT NULL, `status` TEXT NOT NULL, " +
    "`created_at` INTEGER NOT NULL, `qid` TEXT, `title` TEXT, `theme_id` TEXT, `theme_label` TEXT, `summary` TEXT, " +
    "`text` TEXT, `url` TEXT, `views` INTEGER, `image_url` TEXT, `image_artist` TEXT, `image_license` TEXT, " +
    "`image_license_url` TEXT, `image_page` TEXT, PRIMARY KEY(`id`))"

/**
 * v4 → v5 : les modèles « Viande » (arrêter) et « Journée végétarienne » (commencer) sont fusionnés dans
 * « Manger végétarien ». Les habitudes créées depuis « Viande » sont rattachées au nouveau modèle (fiche,
 * badge « Veggie ») ; leur nom, leur mode et leur historique ne changent pas. Le schéma ne change pas.
 */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        for ((old, new) in LEGACY_TEMPLATE_IDS) {
            db.execSQL(
                "UPDATE habit SET template_id = ?, updated_at = ? WHERE template_id = ?",
                arrayOf<Any>(new, System.currentTimeMillis(), old),
            )
        }
    }
}

/** v5 → v6 : liste « À faire » et objectifs « tâches » calculés depuis cette liste. */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `habit` ADD COLUMN `counts_tasks` INTEGER NOT NULL DEFAULT 0")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `todo` (`id` TEXT NOT NULL, `text` TEXT NOT NULL, `done_on` TEXT, " +
                "`archived_at` INTEGER, `sort_order` INTEGER NOT NULL, `created_at` INTEGER NOT NULL, " +
                "`updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`))",
        )
    }
}

/**
 * v6 → v7 : la liste « À faire » devient indépendante des objectifs. Les objectifs « tâches » de la v0.4.0
 * redeviennent des objectifs « nombre » classiques : la valeur jusque-là calculée (tâches cochées par jour)
 * est enregistrée comme saisie, pour garder l'historique, les séries et les badges.
 * La colonne `counts_tasks` reste (toujours 0) : la supprimer imposerait de recréer `habit` et ses clés étrangères.
 */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        val now = System.currentTimeMillis()
        val doneByDay = "SELECT done_on, COUNT(*) AS n FROM todo WHERE done_on IS NOT NULL GROUP BY done_on"
        // Saisies existantes (note, humeur…) : la quantité, jamais enregistrée, prend le compte du jour.
        db.execSQL(
            "UPDATE entry SET quantity = (SELECT n FROM ($doneByDay) d WHERE d.done_on = entry.date), updated_at = $now " +
                "WHERE habit_id IN (SELECT id FROM habit WHERE counts_tasks = 1)",
        )
        // Jours avec des tâches cochées mais sans saisie.
        db.execSQL(
            "INSERT OR IGNORE INTO entry (id, habit_id, date, binary_value, quantity, is_pause, note, mood, trigger_id, " +
                "created_at, updated_at) SELECT 'tasks-' || h.id || '-' || d.done_on, h.id, d.done_on, NULL, d.n, 0, " +
                "NULL, NULL, NULL, $now, $now FROM habit h, ($doneByDay) d WHERE h.counts_tasks = 1",
        )
        db.execSQL("UPDATE habit SET counts_tasks = 0, updated_at = $now WHERE counts_tasks = 1")
    }
}

val ALL_MIGRATIONS = arrayOf(MIGRATION_1_2, MIGRATION_2_4, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
