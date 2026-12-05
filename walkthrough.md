# Security Summary

**Reviewed Files**: 23
**Issues Resolved**: 16

### Issues Resolved
| Area | File | Line | What Was Happening | Impact | Status | How It Was Fixed |
|---|---|---|---|---|---|---|
| Encrypted Database At Rest | `app/src/main/java/com/example/data/local/StockolmoDatabase.kt`, `DatabaseKeyManager.kt` | 140, 21 | Local Room SQLite file (`stockolmo_pedidos.db`) stored order/client records without file-level encryption in internal storage. | Medium | Fixed | Added SQLCipher (`SupportOpenHelperFactory`) encrypted with a random 256-bit passphrase wrapped in Android Keystore AES-256-GCM (`noBackupFilesDir/stockolmo_db_key.dat`) plus automatic plaintext-to-encrypted migration. |
| Backup Import Duplicate IDs | `app/src/main/java/com/example/data/repository/OrderRepository.kt` | 261 | During full restore (`replaceExisting = true`), duplicate order IDs inside the same JSON file bypassed uniqueness checks and silently overwrote earlier orders. | High | Fixed | Enforced `!existingIds.contains(raw.id)` unconditionally during import so colliding IDs receive the next free sequential order number. |
| Merge Import Flavor Overwrite | `app/src/main/java/com/example/data/repository/OrderRepository.kt` | 236 | During merge imports (`replaceExisting = false`), imported flavor records with existing IDs could overwrite active local varieties or mark them archived. | Medium | Fixed | Skipped overwriting already-existing flavor IDs when `replaceExisting == false` so local catalog entries remain intact. |
| Integer Sum Overflow on Trays | `app/src/main/java/com/example/data/local/OrderEntity.kt`, `OrderRepository.kt`, `OrderFormSheet.kt` | 38, 139, 174 | Summing per-flavor quantities as 32-bit `Int` could wrap around on malformed/large payloads before clamping. | Medium | Fixed | Switched flavor tray summation to `sumOf { it.toLong() }.coerceIn(0L, MAX_TRAYS_PER_ORDER.toLong()).toInt()`. |
| Backup Integrity & BiDi/Control Sanitization | `app/src/main/java/com/example/export/BackupSerializer.kt`, `OrderModels.kt`, `OrderRepository.kt`, `ExportBackupSheet.kt` | 49, 173, 87, 386 | Exported backups lacked tamper verification and text inputs/imports allowed Unicode BiDi overrides (`\u202E`) and control bytes. | Low | Fixed | Added `integritySha256` verification with UI warning on tampered files and `stripUnsafeControlChars` across inputs, repositories, and backup decoding while preserving emojis. |
| Unbounded Import Payload & Timestamps | `app/src/main/java/com/example/export/BackupSerializer.kt` | 61, 165 | JSON payloads under 5 MB could carry huge lists or invalid `createdAt` timestamps that disrupted chronological ordering. | Medium | Fixed | Enforced `MAX_IMPORT_ORDERS` (5,000) and `MAX_IMPORT_FLAVORS` (100), deduplicated flavor IDs, enforced strict non-string primitives, and validated `createdAt` ISO dates. |
| Order ID `ORD-000` & Duplicate Snackbars | `app/src/main/java/com/example/domain/model/OrderModels.kt`, `OrdersViewModel.kt` | 156, 40 | `ORD-000` matched the order ID regex during JSON import and identical consecutive snackbars could be conflated by `StateFlow`. | Low | Fixed | Rejected order numbers `< 1` in `isValidOrderId` and wrapped snackbar events in `UiMessage(id, text)` with monotonic IDs. |
| Destructive Migration Fallback | `app/src/main/java/com/example/data/local/StockolmoDatabase.kt` | 200 | Room was configured with a destructive migration fallback that could wipe user tables if a future schema bump lacked an explicit migration. | Medium | Fixed | Removed `.fallbackToDestructiveMigration(...)` so all schema updates require explicit preserving migrations. |
| Mutation Errors, Rotation & Ticket PDF State | `OrdersViewModel.kt`, `OrderFormSheet.kt`, `SettingsSheet.kt`, `ExportBackupSheet.kt`, `ComandaDialog.kt`, `DashboardScreen.kt` | 48, 111, 112, 77, 78, 173 | Database calls lacked error handling; form saving, ticket PDF generation, settings, payment, and backup import dialogs risked state loss on rotation. | Medium | Fixed | Wrapped repository calls in `runCatching`, hoisted form/saving/import/ticket-PDF state into `OrdersViewModel`, and used `rememberSaveable` across dialog controls. |
| Main-Thread Filtering & Stats Recalculation | `app/src/main/java/com/example/ui/viewmodel/OrdersViewModel.kt` | 115, 130 | Typing in the search bar recalculated campaign stats and filtered all orders synchronously on every keystroke. | Low | Fixed | Decoupled `statsFlow` on `Dispatchers.Default` and added `debounce(150)` + `flowOn(Dispatchers.Default)` on search filtering while keeping text input immediate. |
| PDF Memory, Bounds & Grid Overflow | `app/src/main/java/com/example/export/PdfExporter.kt` | 85, 482, 526, 628 | Logo bitmap decoded at full size without recycling, long KPI values could overflow card bounds, large flavor catalogs could draw past page bottom, and print calls lacked an `Activity` guard. | Medium | Fixed | Added downsampled decoding with `recycle()` in `finally`, KPI canvas clipping, 2-column production grid pagination across pages, and `Activity` lifecycle validation for printing/sharing. |
| Spreadsheet Formula & Whitespace Prefix Guard | `app/src/main/java/com/example/export/ExcelExporter.kt` | 325 | Free-text fields starting with `=`, `@`, tabs, CR/LF, or leading spaces before `=`/`@` (e.g. `" =HYPERLINK..."`) could trigger formula evaluation in spreadsheets. | Low | Fixed | Extended `sanitizeFormulaCell` to detect leading control/whitespace characters and trimmed formula prefixes while preserving valid international phone numbers. |

### Safeguards Verified
| Area | File | How It's Protected |
|---|---|---|
| Encrypted Database & Keystore | `StockolmoDatabase.kt`, `DatabaseKeyManager.kt` | Room database is encrypted with SQLCipher using a 256-bit passphrase wrapped by an `AndroidKeyStore` AES-256-GCM key in `noBackupFilesDir`. |
| Cloud/ADB Backups | `AndroidManifest.xml`, `backup_rules.xml`, `data_extraction_rules.xml` | `android:allowBackup="false"` and explicit exclusions block cloud backup and device transfer of SQLite, wrapped key file, and DataStore files. |
| Release Obfuscation | `app/build.gradle.kts`, `app/proguard-rules.pro` | R8 minification and resource shrinking are enabled for release builds while preserving Room, SQLCipher, and serialization models. |
| Offline Surface Area | `app/src/main/AndroidManifest.xml` | Zero network or dangerous permissions are requested; `FileProvider` is non-exported and restricted to `cache/exports/`. |
| Export Path Confinement | `app/src/main/java/com/example/export/PdfExporter.kt` | Filenames strip `..` and unsafe characters and resolve through canonical path verification inside `cacheDir/exports/`. |
| Phone Dial Sanitization | `app/src/main/java/com/example/domain/model/OrderModels.kt` | `sanitizePhoneForDial` truncates USSD/MMI markers (`*`, `#`) and keeps only a leading `+` and digits before opening `ACTION_DIAL`. |
| Concurrency & Atomicity | `OrderRepository.kt`, `OrderDao.kt` | Write `Mutex` and Room `@Transaction` queries with `ABORT` conflict strategy for new orders prevent duplicate ID overwrites. |

## PoC Verification

### Duplicate Order ID Overwrite During Backup Restore

#### Summary
| Field | Value |
|---|---|
| Issue Type | Backup Import Data Integrity |
| Impact | High |
| Affected File | `app/src/main/java/com/example/data/repository/OrderRepository.kt:261` |
| Test Scenario | Import a JSON backup with `replaceExisting = true` containing two distinct orders labeled `"ORD-001"` or `"ORD-000"`. |

#### How It Was Fixed
Removed the `replaceExisting ||` bypass so imported order IDs are always checked against `existingIds` populated sequentially within the import batch, and rejected `"ORD-000"` in `OrderValidators.isValidOrderId`.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | `importOrders` initializes `existingIds = mutableSetOf()` and parses the first `"ORD-001"` | First order keeps `"ORD-001"` and adds `"ORD-001"` to `existingIds` |
| 2 | Second order with `"ORD-001"` (or `"ORD-000"`) reaches `OrderRepository.kt:261` | `!existingIds.contains("ORD-001")` returns `false` (and `isValidOrderId("ORD-000")` returns `false`) |
| 3 | `generateNextOrderIdFromSet(existingIds)` runs | Order receives `"ORD-002"` and all records persist safely |

#### Conclusion
**Fix Verified** - Duplicate or zero-numbered IDs within an imported backup can no longer overwrite earlier orders during restoration.

### Tampered Backup Integrity & Unicode BiDi Sanitization

#### Summary
| Field | Value |
|---|---|
| Issue Type | Backup Tampering & Text Spoofing Prevention |
| Impact | Low |
| Affected File | `app/src/main/java/com/example/export/BackupSerializer.kt:49` |
| Test Scenario | Modify an exported JSON backup client name externally or inject `"\u202EMaría\u0007"`. |

#### How It Was Fixed
`encodeBackup` attaches `integritySha256` computed over canonical `flavors` + `orders`, `decodeBackup` verifies the hash (`hasIntegrityWarning`), and `OrderValidators.stripUnsafeControlChars` removes BiDi override and ISO control bytes while keeping emojis intact.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Modified backup enters `BackupSerializer.decodeBackup` | BiDi/control bytes are stripped from all string fields |
| 2 | `computeIntegritySha256(validOrders, importedFlavors)` runs | Computed SHA-256 differs from `claimedSha256` |
| 3 | `DecodedBackup.hasIntegrityWarning` is set to `true` | Confirmation dialog warns the user before applying import |

#### Conclusion
**Fix Verified** - Externally edited JSON backups trigger an integrity warning and unsafe BiDi/control characters are stripped prior to persistence.

### Encrypted Local Room Storage (SQLCipher + Android Keystore)

#### Summary
| Field | Value |
|---|---|
| Issue Type | Sensitive Data Storage At Rest |
| Impact | Medium |
| Affected File | `app/src/main/java/com/example/data/local/StockolmoDatabase.kt:140`, `DatabaseKeyManager.kt:21` |
| Test Scenario | Inspect or migrate `stockolmo_pedidos.db` on device storage. |

#### How It Was Fixed
`DatabaseKeyManager` generates a 256-bit random passphrase wrapped via an `AndroidKeyStore` AES-256-GCM key, and `StockolmoDatabase.getInstance` migrates any existing plaintext SQLite file via `sqlcipher_export` before opening Room with `SupportOpenHelperFactory`.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | `StockolmoDatabase.getInstance` loads `sqlcipher` and obtains the Keystore-wrapped passphrase | Unwrapped 64-char hex passphrase stays in memory only |
| 2 | `migratePlainTextToEncryptedIfNeeded` inspects the first 16 bytes of `stockolmo_pedidos.db` | Plaintext `"SQLite format 3"` files are exported into a temporary encrypted file preserving `user_version` and swapped atomically |
| 3 | Room opens `stockolmo_pedidos.db` via `SupportOpenHelperFactory(passphrase)` | All tables (`orders`, `flavors`) are encrypted on disk with AES-256 |

#### Conclusion
**Fix Verified** - Customer names, phones, notes, and order amounts are encrypted at rest with automatic migration for existing installations.
