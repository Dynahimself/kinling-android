# Kinling Protocol Specification (v1)

Shared contract between `kinling-server` (FastAPI + SQLite + WebSocket + OpenAI-compatible LLM brain) and `kinling-android` (Kotlin + Jetpack Compose + Waydroid + Home-Screen Widget).

All timestamps are ISO-8601 UTC strings (e.g. `2026-12-31T14:30:00Z`).
All error responses return JSON: `{"detail": "human-readable message", "code": "machine_code"}`.

---

## 1. Domain Enums (Wire Values — Never Rename)

- **Species (`species`)** (13):
  `panda`, `red_panda`, `fox`, `bunny`, `bear`, `kitten`, `puppy`, `penguin`, `otter`, `froglet`, `bat`, `chinchilla`, `snake`
- **Sleep Schedule (`sleep_schedule`)**:
  `diurnal`, `nocturnal`, `crepuscular`, `basker`
- **Bath Style (`bath_style`)**:
  `bubble`, `dust`, `mist`, `splash`
- **Coat / Color Variant (`coat`)**:
  `classic`, `cream`, `cinnamon`, `berry`, `sky`, `moss`
- **Starting Spark (`spark`)**:
  `gentle`, `chaotic`, `curious`, `dreamy`, `bold`
- **Growth Stage (`stage`)**:
  `egg` (0–49 XP), `baby` (50–199 XP), `toddler` (200–499 XP), `little_kid` (500–999 XP), `big_kid` (1000+ XP)
- **Mood (`mood`)**:
  `happy`, `cozy`, `excited`, `curious`, `sleepy`, `hungry`, `messy`, `shy`, `clingy`, `proud`
- **Pose (`pose`)**:
  `idle`, `wave`, `eat`, `splash`, `sleep`, `bounce`, `draw`, `cuddle`, `peek`, `think`
- **Room (`room`)**:
  `nursery`, `kitchen`, `bath`, `backyard`
- **Accessory (`accessory`)**:
  `none`, `leaf_crown`, `star_beanie`, `cozy_scarf`, `rain_hat`, `flower_clip`, `tiny_overalls`, `sleep_cap`, `ribbon_bow`, `explorer_pack`
- **Avatar Color (`avatar_color`)**:
  `sage`, `peach`, `sky`, `lavender`, `butter`, `rose`
- **Avatar Badge (`avatar_badge`)**:
  `star`, `heart`, `moon`, `leaf`, `sun`, `cloud`
- **Action Type (`action_type`)**:
  `feed`, `bath`, `sleep`, `wake`, `play`, `comfort`, `adventure`, `story`, `draw`, `teach`, `chat`, `warm_egg`, `minigame`

---

## 2. Authentication & Parents

### `GET /api/v1/health` (No Auth)
Returns server status and basic household metadata (never exposes secrets or parent memories).
```json
{
  "ok": true,
  "app": "kinling-server",
  "version": "1.0.0",
  "household_name": "Our Nursery",
  "llm_configured": true,
  "model": "gpt-4o-mini",
  "parent_count": 2,
  "kid_count": 1
}
```

### `POST /api/v1/auth/verify` (No Auth)
Request: `{"password": "..."}`
Response `200`:
```json
{
  "ok": true,
  "household_name": "Our Nursery",
  "parents": [
    {
      "id": "p_abc",
      "display_name": "Alex",
      "kid_calls_me": "Dada",
      "avatar_color": "sage",
      "avatar_badge": "star",
      "last_seen_at": "2026-12-31T14:30:00Z"
    }
  ]
}
```
Response `401`: `{"detail": "Wrong household password", "code": "invalid_password"}`

### `POST /api/v1/auth/session` (No Auth)
Log in as an existing parent OR create a new parent profile in one step.
Request (existing parent):
```json
{"password": "...", "parent_id": "p_abc"}
```
Request (new parent):
```json
{
  "password": "...",
  "create_parent": {
    "display_name": "Sam",
    "kid_calls_me": "Mama",
    "avatar_color": "rose",
    "avatar_badge": "heart"
  }
}
```
Response `200`:
```json
{
  "token": "knl_...",
  "parent": {
    "id": "p_xyz",
    "display_name": "Sam",
    "kid_calls_me": "Mama",
    "avatar_color": "rose",
    "avatar_badge": "heart",
    "last_seen_at": "2026-12-31T14:30:00Z"
  },
  "household_name": "Our Nursery"
}
```

### Authenticated Header
All subsequent endpoints require `Authorization: Bearer <token>`.

### `POST /api/v1/auth/logout`
Revokes current bearer token. Returns `{"ok": true}`.

### `GET /api/v1/parents`
Returns `{"parents": [ParentSummary...], "me": ParentSummary}`.

### `PATCH /api/v1/parents/me`
Body (all optional): `{"display_name": "...", "kid_calls_me": "...", "avatar_color": "...", "avatar_badge": "..."}`
Returns updated `ParentSummary`.

---

## 3. Kids & Household Nursery

### `GET /api/v1/kids`
Returns `{"kids": [KidSummary...], "household_name": "...", "household_coins": 120}`.

`KidSummary`:
```json
{
  "id": "k_123",
  "name": "Mochi",
  "species": "panda",
  "coat": "classic",
  "spark": "gentle",
  "stage": "toddler",
  "growth_xp": 265,
  "next_stage_xp": 500,
  "mood": "cozy",
  "pose": "wave",
  "room": "nursery",
  "is_sleeping": false,
  "equipped_accessory": "leaf_crown",
  "unlocked_accessories": ["none", "leaf_crown", "sleep_cap"],
  "needs": {
    "hunger": 82.0,
    "energy": 74.0,
    "hygiene": 91.0,
    "comfort": 88.0,
    "curiosity": 65.0
  },
  "widget_thought": "Dada! I made a cloud in the bath!",
  "unread_notes_count": 1,
  "last_interaction_at": "2026-12-31T14:25:00Z",
  "last_parent_name": "Sam",
  "created_at": "2026-12-28T10:00:00Z",
  "species_profile": {
    "sleep_schedule": "diurnal",
    "bath_style": "bubble",
    "care_tip": "Loves bamboo snacks and cozy night sleep",
    "loved_foods": ["bamboo_dumplings", "honey_pancakes"]
  },
  "care_alerts": [
    {
      "kind": "bath",
      "urgency": "soon",
      "title": "Mochi needs a bath",
      "body": "Sticky paws after playtime! Time for a warm bubble bath."
    }
  ]
}
```
(`household_coins`, `species_profile`, and `care_alerts` are additive v1.2 fields.)

### `POST /api/v1/kids`
Adopt a new animal-kid (can start as an egg or hatch immediately).
Request:
```json
{
  "name": "Mochi",
  "species": "panda",
  "coat": "classic",
  "spark": "gentle",
  "start_as_egg": true
}
```
Response `201`:
```json
{
  "kid": KidDetail,
  "arrival_reply": {
    "text": "The warm cream egg wiggles softly in your hands...",
    "emote": "wiggle",
    "mood": "cozy",
    "pose": "cuddle",
    "doodle_tag": "egg"
  }
}
```

### `GET /api/v1/kids/{kid_id}`
Returns `KidDetail` (extends `KidSummary`):
```json
{
  "...KidSummary fields...",
  "personality": {
    "warmth": 64.0,
    "curiosity": 58.0,
    "playfulness": 61.0,
    "bravery": 47.0,
    "gentleness": 72.0,
    "expressiveness": 59.0
  },
  "favorites": [
    {
      "id": "f_1",
      "kind": "food",
      "item": "Honey Pancakes",
      "sentiment": "loves",
      "note": "Calls them sunny circles",
      "created_at": "2026-12-31T14:00:00Z"
    }
  ],
  "my_bond": {
    "parent_id": "p_abc",
    "closeness": 68.0,
    "trust": 74.0,
    "dynamic_note": "Loves when Dada does silly monster voices at bath time",
    "interaction_count": 19,
    "last_seen_at": "2026-12-31T14:20:00Z"
  },
  "co_parents": [
    {
      "parent_id": "p_xyz",
      "display_name": "Sam",
      "kid_calls_me": "Mama",
      "avatar_color": "rose",
      "avatar_badge": "heart",
      "last_interaction_at": "2026-12-31T13:50:00Z",
      "last_action_summary": "Read a bedtime star story"
    }
  ],
  "recent_journal": [JournalEntry...],
  "unread_notes": [FridgeNote...]
}
```

### `PATCH /api/v1/kids/{kid_id}`
Update kid settings: `{"name"?, "room"?, "coat"?, "equipped_accessory"?}`. Returns `KidDetail`.

### `POST /api/v1/kids/{kid_id}/hatch`
Hatch an egg into a `baby`. Returns `InteractionResponse` with the hatching celebration!

### `DELETE /api/v1/kids/{kid_id}`
Archive/remove a kid from the nursery (requires explicit confirmation in UI). Returns `{"ok": true}`.

---

## 4. Interactions, Activities, Chat & Mini-Games

### `GET /api/v1/catalog`
Returns all available structured activity options (foods, bath routines, sleep routines, play/adventures, art prompts, comfort actions, mini-games, species metadata, accessories) so the client and server stay 100% in sync while the client also ships built-in defaults.

### `POST /api/v1/kids/{kid_id}/interact`
Request:
```json
{
  "action_type": "feed",
  "option_id": "honey_pancakes",
  "message": "Made you warm pancakes with berries!",
  "minigame_result": null
}
```
(`option_id`, `message`, and `minigame_result` are all optional depending on `action_type`.)
`minigame_result` shape: `{"game": "peek_a_boo" | "block_tower" | "music_jam" | "star_catch", "score": 6, "detail": "stacked 6 blocks"}`.

Response `200` (`InteractionResponse`):
```json
{
  "kid": KidDetail,
  "reply": {
    "text": "Dada!! Sunny pancakes!! *wiggly paws* Can Mama have one too?",
    "emote": "nom",
    "mood": "excited",
    "pose": "eat",
    "doodle_tag": "pancake"
  },
  "tool_effects": [
    {"type": "parent_memory_added", "summary": "Remembered you make warm berry pancakes"},
    {"type": "favorite_learned", "summary": "Loves Honey Pancakes"},
    {"type": "fridge_note_left", "summary": "Left a note for Sam"}
  ],
  "stage_up": {
    "previous_stage": "baby",
    "new_stage": "toddler",
    "unlocked_accessories": ["star_beanie"],
    "celebration_note": "Mochi can string silly little sentences together now!"
  },
  "journal_entry": {
    "id": "j_99",
    "kid_id": "k_123",
    "parent_id": "p_abc",
    "parent_name": "Alex",
    "action_type": "feed",
    "option_id": "honey_pancakes",
    "parent_message": "Made you warm pancakes with berries!",
    "kid_reply": "Dada!! Sunny pancakes!! *wiggly paws* Can Mama have one too?",
    "mood": "excited",
    "emote": "nom",
    "tool_effects": [...],
    "created_at": "2026-12-31T14:32:00Z"
  },
  "llm_used": true,
  "household_coins": 110,
  "coins_delta": -10
}
```
(`stage_up` is `null` if no stage transition occurred. `household_coins` and `coins_delta` are additive v1.2 fields. If an option has `cost > 0` and the household has fewer coins, `/interact` returns `409` with `{"detail": "...", "code": "insufficient_coins", "required": 15, "balance": 8}`. Free essential options always have `cost: 0`.)

---

## 4B. Shared Household Wallet & Game Earnings (v1.2)

Coins are shared across all parents in the household (zero real money, zero ads). Parents earn coins by playing Kinling mini-games (`peek_a_boo`, `block_tower`, `star_catch`) and integrated arcade games (`block`, `crystal`, `words`), and spend them on special meals, baths, crafts, and treats.

### `GET /api/v1/wallet`
Returns current shared coin balance and recent wallet activity:
```json
{
  "coins": 145,
  "recent": [
    {
      "id": "w_1",
      "parent_name": "Alex",
      "delta": 24,
      "source": "block",
      "detail": "Block · Flux (score 1420)",
      "created_at": "2026-12-31T14:35:00Z"
    }
  ]
}
```

### `POST /api/v1/wallet/earn`
Credit shared household coins after completing an arcade or mini-game run. Server computes the fair payout deterministically from `(source, mode, score, duration_seconds)` with anti-abuse caps:
Request:
```json
{
  "source": "block" | "crystal" | "words" | "peek_a_boo" | "block_tower" | "star_catch",
  "mode": "pure" | "classic" | "daily" | "zen" | "blitz" | "flux" | "arcane" | "cipher" | "minigame",
  "score": 1420,
  "duration_seconds": 95,
  "kid_id": "k_123"
}
```
Response `200`:
```json
{
  "coins": 169,
  "earned": 24,
  "capped": false,
  "note": "Earned 24 coins from Block (Flux)!"
}
```

---

## 5. Memories, Scrapbook & Fridge Notes

### `GET /api/v1/kids/{kid_id}/memories`
Returns memories organized by parent (strictly attributed to the right parent so the kid never mixes parents up, while remaining open to the whole family — no secrecy wall!):
```json
{
  "my_memories": [
    {
      "id": "m_1",
      "parent_id": "p_abc",
      "parent_name": "Alex",
      "category": "habit",
      "fact": "Dada always makes silly monster voices during bubble baths",
      "emotional_weight": 4,
      "pinned": true,
      "source": "llm",
      "created_at": "2026-12-30T19:00:00Z",
      "updated_at": "2026-12-30T19:00:00Z"
    }
  ],
  "family_memories": [...],
  "shared_milestones": [
    {
      "id": "s_1",
      "title": "First Pillow Fort",
      "detail": "Built a giant blanket cave with both parents during rain",
      "mood": "proud",
      "involved_parents": ["Alex", "Sam"],
      "created_at": "2026-12-30T21:15:00Z"
    }
  ],
  "favorites": [...],
  "my_bond": {...},
  "keepsakes": [
    {
      "id": "ks_1",
      "kind": "drawing",
      "title": "Bumpy Green Frog",
      "detail": "Painted in the backyard with Dada after puddle stomping",
      "made_with": ["Alex"],
      "created_at": "2026-12-31T14:20:00Z"
    }
  ],
  "promises": [
    {
      "id": "pr_1",
      "kind": "promise",
      "title": "Build a pillow fort tonight",
      "detail": "Dada promised we would build a giant blanket cave after dinner",
      "status": "open",
      "visibility": "shared",
      "with_parent_name": "Alex",
      "note": "",
      "created_at": "2026-12-31T14:25:00Z",
      "updated_at": "2026-12-31T14:25:00Z"
    }
  ],
  "co_parent_highlights": [
    {
      "parent_id": "p_xyz",
      "display_name": "Sam",
      "kid_calls_me": "Mama",
      "recent_actions": ["Played Star Catch (score 11)", "Read a bedtime star story"],
      "last_interaction_at": "2026-12-31T13:50:00Z"
    }
  ]
}
```
(`family_memories`, `keepsakes`, `promises`, and `co_parent_highlights` are additive v1.1 fields; `family_memories` contains all per-parent memories across the household labeled with `parent_id` and `parent_name`, while `my_memories` remains the current parent's filtered list for backwards compatibility.)

### `GET /api/v1/kids/{kid_id}/world` (v1.1)
Returns the kid's scripted action ledger & shared family world summary for parents to inspect or ask about:
```json
{
  "keepsakes": [...],
  "promises": [...],
  "co_parent_highlights": [...],
  "action_stats": {
    "total_interactions": 42,
    "by_action": {"feed": 12, "play": 9, "bath": 5, "minigame": 4},
    "best_minigames": {"block_tower": 9, "star_catch": 14, "peek_a_boo": 6},
    "top_options": [{"option_id": "honey_pancakes", "label": "Honey Pancakes", "count": 5}]
  }
}
```

### `POST /api/v1/kids/{kid_id}/memories`
Parent adds a manual memory for themselves:
`{"category": "promise" | "habit" | "moment" | "preference" | "inside_joke", "fact": "...", "emotional_weight": 3, "pinned": false}`
Returns created `ParentMemory`.

### `PATCH /api/v1/kids/{kid_id}/memories/{memory_id}`
Update `fact`, `category`, `emotional_weight`, or `pinned`. Returns `404` if memory does not exist for this kid.

### `DELETE /api/v1/kids/{kid_id}/memories/{memory_id}`
Deletes the memory. Returns `404` if memory does not exist for this kid.

### `GET /api/v1/kids/{kid_id}/notes`
Returns `{"notes": [FridgeNote...]}` addressed to the current parent (newest first).
```json
{
  "id": "n_1",
  "kid_id": "k_123",
  "from_parent_name": "Alex",
  "target_parent_id": "p_xyz",
  "message": "Mama! Dada and I built a 7-block tower and I didn't even cry when it fell!",
  "doodle_motif": "blocks",
  "is_read": false,
  "created_at": "2026-12-31T14:32:00Z"
}
```

### `POST /api/v1/kids/{kid_id}/notes/{note_id}/read`
Marks a fridge note read. Returns `{"ok": true}`.

### `GET /api/v1/kids/{kid_id}/journal?limit=40&before_id=`
Paginated shared care & conversation journal: `{"entries": [JournalEntry...], "has_more": false}`.

---

## 6. Home-Screen Widget Snapshot

### `GET /api/v1/widget?kid_id=` (optional `kid_id`, defaults to most recently active kid)
Ultra-lightweight payload (<1 KB) for Android `AppWidgetProvider` / `WorkManager`:
```json
{
  "kid_id": "k_123",
  "name": "Mochi",
  "species": "panda",
  "coat": "classic",
  "stage": "toddler",
  "mood": "cozy",
  "pose": "wave",
  "room": "nursery",
  "is_sleeping": false,
  "equipped_accessory": "leaf_crown",
  "thought_bubble": "Dada! I found a shiny pebble!",
  "needs": {"hunger": 82.0, "energy": 74.0, "hygiene": 91.0, "comfort": 88.0, "curiosity": 65.0},
  "unread_notes_count": 1,
  "last_parent_name": "Sam",
  "updated_at": "2026-12-31T14:32:00Z",
  "household_coins": 145,
  "care_alerts": [
    {"kind": "bath", "urgency": "soon", "title": "Mochi needs a bath", "body": "Time for a warm bubble bath!"}
  ]
}
```
(Widget payload MUST remain strictly `< 1024` bytes even with `care_alerts` — cap/trim alerts in `/widget` to at most the 2 highest-priority short alerts!)

---

## 7. Real-Time Sync WebSocket

### `WS /api/v1/ws?token=<bearer_token>` (or `Authorization: Bearer <token>` header)
Server broadcasts JSON frames to all connected parents in the household:
- `{"type": "connected", "payload": {"parent_id": "...", "online_parent_ids": [...]}}`
- `{"type": "kid_updated", "payload": {"kid_id": "...", "kid": KidSummary}}`
- `{"type": "interaction", "payload": {"kid_id": "...", "journal_entry": JournalEntry, "kid": KidSummary}}`
- `{"type": "fridge_note", "payload": {"kid_id": "...", "target_parent_id": "...", "note": FridgeNote}}`
- `{"type": "wallet_updated", "payload": {"coins": 169, "delta": 24, "parent_name": "Alex", "source": "block", "detail": "Block · Flux (score 1420)"}}`
- `{"type": "parent_presence", "payload": {"online_parent_ids": [...]}}`
- `{"type": "ping", "payload": {"ts": "..."}}`
Client may send `{"type": "pong"}`.
