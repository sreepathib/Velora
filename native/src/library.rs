use rusqlite::{Connection, params};
use std::sync::{Arc, Mutex};

#[derive(Debug, thiserror::Error, uniffi::Error)]
pub enum LibraryError {
    #[error("{detail}")]
    Storage { detail: String },
}

impl From<rusqlite::Error> for LibraryError {
    fn from(value: rusqlite::Error) -> Self {
        Self::Storage {
            detail: value.to_string(),
        }
    }
}
type Result<T> = std::result::Result<T, LibraryError>;

#[derive(Clone, Debug, PartialEq, uniffi::Record)]
pub struct Track {
    pub uri: String,
    pub title: String,
    pub artist: String,
    pub album: String,
    pub duration_ms: i64,
}

#[derive(uniffi::Object)]
pub struct MusicLibrary {
    db: Mutex<Connection>,
}

#[uniffi::export]
impl MusicLibrary {
    #[uniffi::constructor]
    pub fn open(path: String) -> Result<Arc<Self>> {
        let db = Connection::open(path)?;
        db.execute_batch("PRAGMA foreign_keys=ON;
            CREATE TABLE IF NOT EXISTS tracks(uri TEXT PRIMARY KEY,title TEXT NOT NULL,artist TEXT NOT NULL,album TEXT NOT NULL,duration INTEGER NOT NULL,favorite INTEGER DEFAULT 0);
            CREATE TABLE IF NOT EXISTS history(id INTEGER PRIMARY KEY,uri TEXT REFERENCES tracks ON DELETE CASCADE);
            CREATE TABLE IF NOT EXISTS lists(name TEXT PRIMARY KEY);
            CREATE TABLE IF NOT EXISTS entries(id INTEGER PRIMARY KEY,name TEXT REFERENCES lists ON DELETE CASCADE,uri TEXT REFERENCES tracks ON DELETE CASCADE, UNIQUE(name,uri));")?;
        Ok(Arc::new(Self { db: Mutex::new(db) }))
    }
    pub fn sync(&self, tracks: Vec<Track>) -> Result<()> {
        let mut db = self.db.lock().unwrap();
        let tx = db.transaction()?;
        tx.execute_batch(
            "CREATE TEMP TABLE IF NOT EXISTS scanned(uri TEXT PRIMARY KEY); DELETE FROM scanned;",
        )?;
        for t in tracks {
            let title = t.title.trim();
            let artist = t.artist.trim();
            tx.execute("INSERT INTO tracks(uri,title,artist,album,duration) VALUES(?,?,?,?,?) ON CONFLICT(uri) DO UPDATE SET title=excluded.title,artist=excluded.artist,album=excluded.album,duration=excluded.duration",
                params![t.uri,if title.is_empty() {"Untitled"} else {title},if artist.is_empty() || artist=="<unknown>" {"Unknown artist"} else {artist},t.album.trim(),t.duration_ms.max(0)])?;
            tx.execute("INSERT OR IGNORE INTO scanned VALUES(?)", [t.uri])?;
        }
        tx.execute(
            "DELETE FROM tracks WHERE uri NOT IN (SELECT uri FROM scanned)",
            [],
        )?;
        tx.commit()?;
        Ok(())
    }
    pub fn search(
        &self,
        query: String,
        favorites: bool,
        history: bool,
        playlist: Option<String>,
    ) -> Result<Vec<Track>> {
        let db = self.db.lock().unwrap();
        let mut stmt=db.prepare("SELECT t.uri,title,artist,album,duration FROM tracks t
            LEFT JOIN entries e ON e.uri=t.uri AND e.name=?1
            LEFT JOIN (SELECT uri,max(id) AS last FROM history GROUP BY uri) h ON h.uri=t.uri
            WHERE (?1 IS NULL OR e.id IS NOT NULL) AND (NOT ?2 OR favorite) AND (NOT ?3 OR last IS NOT NULL)
            ORDER BY CASE WHEN ?3 THEN last END DESC,e.id,title COLLATE NOCASE,t.uri")?;
        let needle = query.trim().to_lowercase();
        let mut tracks = Vec::new();
        for row in stmt.query_map(params![playlist, favorites, history], |r| {
            Ok(Track {
                uri: r.get(0)?,
                title: r.get(1)?,
                artist: r.get(2)?,
                album: r.get(3)?,
                duration_ms: r.get(4)?,
            })
        })? {
            let t = row?;
            if [&t.title, &t.artist, &t.album]
                .iter()
                .any(|s| s.to_lowercase().contains(&needle))
            {
                tracks.push(t)
            }
        }
        Ok(tracks)
    }
    pub fn toggle_favorite(&self, uri: String) -> Result<()> {
        self.db
            .lock()
            .unwrap()
            .execute("UPDATE tracks SET favorite=NOT favorite WHERE uri=?", [uri])?;
        Ok(())
    }
    pub fn played(&self, uri: String) -> Result<()> {
        self.db.lock().unwrap().execute(
            "INSERT INTO history(uri) SELECT uri FROM tracks WHERE uri=?",
            [uri],
        )?;
        Ok(())
    }
    pub fn playlists(&self) -> Result<Vec<String>> {
        let db = self.db.lock().unwrap();
        Ok(db
            .prepare("SELECT name FROM lists ORDER BY name COLLATE NOCASE")?
            .query_map([], |r| r.get(0))?
            .collect::<rusqlite::Result<_>>()?)
    }
    pub fn add_to_playlist(&self, name: String, uri: String) -> Result<()> {
        let name = name.trim();
        if name.is_empty() {
            return Err(LibraryError::Storage {
                detail: "Enter a playlist name".into(),
            });
        }
        let mut db = self.db.lock().unwrap();
        let tx = db.transaction()?;
        tx.execute("INSERT OR IGNORE INTO lists VALUES(?)", [name])?;
        tx.execute(
            "INSERT OR IGNORE INTO entries(name,uri) VALUES(?,?)",
            params![name, uri],
        )?;
        tx.commit()?;
        Ok(())
    }
    pub fn remove_from_playlist(&self, name: String, uri: String) -> Result<()> {
        self.db.lock().unwrap().execute(
            "DELETE FROM entries WHERE name=? AND uri=?",
            params![name, uri],
        )?;
        Ok(())
    }
    pub fn delete_playlist(&self, name: String) -> Result<()> {
        self.db
            .lock()
            .unwrap()
            .execute("DELETE FROM lists WHERE name=?", [name])?;
        Ok(())
    }
}
#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn rescan_preserves_user_data_and_prunes_deleted_music() {
        let db = MusicLibrary::open(":memory:".into()).unwrap();
        let uri = "content://one".to_string();
        let track = Track {
            uri: uri.clone(),
            title: "  Café ".into(),
            artist: "<unknown>".into(),
            album: "".into(),
            duration_ms: 100,
        };
        db.sync(vec![track.clone()]).unwrap();
        db.toggle_favorite(uri.clone()).unwrap();
        db.played(uri.clone()).unwrap();
        db.add_to_playlist("Mix".into(), uri).unwrap();
        db.sync(vec![track]).unwrap();
        let results = db
            .search("CAFÉ".into(), true, true, Some("Mix".into()))
            .unwrap();
        assert_eq!(results[0].artist, "Unknown artist");
        assert_eq!(results[0].title, "Café");
        db.sync(vec![]).unwrap();
        assert!(db.search("".into(), false, false, None).unwrap().is_empty());
        db.delete_playlist("Mix".into()).unwrap();
        assert!(db.playlists().unwrap().is_empty());
    }
}
