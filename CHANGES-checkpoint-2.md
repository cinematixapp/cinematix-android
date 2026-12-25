# Checkpoint 2 — one catalog source, and every read behind an interface

Sits on top of checkpoint 1. Cumulative diff against the original baseline is in
`CHECKPOINT-2.diff`; the checkpoint-1-only diff was delivered separately.

Still not compiled: no Android SDK or Gradle here. Verified by reading the diff,
by grep, by a script that checks every `repository.<member>` call in the UI
resolves to a member of the new interface, and by a brace/paren balance check
over every edited Kotlin file.

## 1. One catalog source instead of a listener per screen

`ContentRepository` used to build a new Firestore listener in several places:

- `allActiveContentSharedFlow`: one listener, but shared with `WhileSubscribed(5000)`, so it was torn down five seconds after the last screen stopped watching and rebuilt, with a fresh read, on the next screen.
- `allContentForSearchFlow`: its own listener on the whole collection, used by search.
- `getAllActiveContentFlow(isAdmin = true)`: a brand new listener on the **unbounded** collection on every call, so the admin path opened one per screen.
- `fetchAllContentFromServer`: its own full `get(Source.SERVER)` on every home refresh, on top of the listeners.

Now there is one `_catalog` StateFlow, fed by one listener:

```kotlin
catalogListener = firestore.collection("content")
    .orderBy("updatedAt", Query.Direction.DESCENDING)
    .limit(CATALOG_LIMIT)          // 500
    .addSnapshotListener { ... _catalog.value = DataWithMetadata(list, snapshot.metadata.isFromCache) }
```

`getAllActiveContentFlow`, `getAllContentForSearch`, `getHeroContentFlow`,
`getTop10Flow`, `getHomeSectionsFlow`, `getContentByCategoryFlow`,
`getFilteredContentFlow`, `fetchAllContentFromServer` and `fetchAllActiveContent`
all derive from it and open nothing of their own. Home therefore has one content
listener instead of three, switching tabs re-uses the same state, and the admin
path no longer opens an unbounded listener.

`fetchAllContentFromServer()` now returns the shared state (waiting up to 10 s for
the first non-empty emission, then falling back to cache) instead of doing its own
read, so opening the app no longer costs a second full pass over the catalog.

`fetchAllWithSnapshots` and `fetchFirestoreContentPaged` were deleted: both were
dead, and both leaked `DocumentSnapshot` into the UI.

## 2. Every read and write behind one interface

New files:

- `data/ContentDataSource.kt` — the interface. 40 members, every read and write the app performs: catalog flows, content and episode lookups, home sections and carousel resolution, site settings and maintenance config, startup ads, watchlist, comments, notifications, FCM token, people, view counter, cache reads.
- `data/FirestoreContentDataSource.kt` — the current implementation, delegating every member to `ContentRepository`. No logic of its own.
- `data/DataSource.kt` — the binding. `DataSource.get()` returns the current implementation; `DataSource.set()` swaps it; `default()` is the single line that names Firestore.

Eleven ViewModels and one screen that used `ContentRepository.getInstance()` now
hold `private val repository: ContentDataSource = DataSource.get()`. The swap to a
different database is: write one class implementing `ContentDataSource`, change the
single line in `DataSource.default()`. No screen changes.

Three members were removed from `ContentRepository` because they leaked Firestore
types into the interface: `getSnapshotForContentId` (replaced by
`getContentByIdFromCache`), `fetchSettingsDocumentFromServer` (replaced by typed
`fetchPinnedDocumentFromServer()` and `fetchTop10DocumentFromServer()`), and
`enqueueMovieDownload`, which was an empty stub.

## What this deliberately does not do

Scheduled visibility is still decided on the device, in one place
(`SchedulerHelper.shouldDisplay`). Moving it to the server needs a field that
exists on every document, which the data does not have today; the `published`
boolean is agreed to be a later change.

Type and category filtering for the Movies, Series, Kids and Ramadan tabs also
stays on the device. Doing it with a Firestore `where` would need the results to
be ordered by a field that is not guaranteed present, and a missing composite
index would silently return nothing; the fetch itself is now bounded and ordered
server-side, which is where the cost was.

## Needs a device

- Cold start on a slow connection: the home screen should paint from the Firestore
  cache and then update, with the catalog loaded once.
- Switching between Home, Movies, Series, Kids, Ramadan and Search and watching
  the Firestore usage panel: there should be one listener on `content`, not one per
  screen.
- Admin account: previewing scheduled items should still show them, now through the
  same single listener.
- A catalog larger than 500 documents is truncated by design. If his catalog can
  exceed that, the number is one constant (`CATALOG_LIMIT`) and the honest fix is
  pagination, which is a separate piece of work.
