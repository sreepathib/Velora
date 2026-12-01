use rand::seq::SliceRandom;
/// Build a unique local queue. Shuffle keeps the requested starting track first.
#[uniffi::export]
pub fn playback_order(uris: Vec<String>, start: String, shuffle: bool) -> Vec<String> {
    let mut seen = std::collections::HashSet::new();
    let mut order: Vec<_> = uris
        .into_iter()
        .filter(|u| {
            (u.starts_with("content://") || u.starts_with("ytmusic:")) && seen.insert(u.clone())
        })
        .collect();
    if shuffle && !order.is_empty() {
        if let Some(pos) = order.iter().position(|u| u == &start) {
            order.swap(0, pos);
        }
        order[1..].shuffle(&mut rand::rng());
    }
    order
}
#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn shuffle_keeps_selected_and_excludes_duplicates_and_network() {
        let result = playback_order(
            ["content://a", "content://b", "content://b", "https://x"]
                .map(String::from)
                .to_vec(),
            "content://b".into(),
            true,
        );
        assert_eq!(result, ["content://b", "content://a"]);
    }
}

#[derive(uniffi::Enum)]
pub enum QueueAction {
    Append,
    MoveEarlier,
    Remove,
}

/// Edit by stable media identity so stale UI indices cannot affect another song.
#[uniffi::export]
pub fn edit_queue(mut uris: Vec<String>, uri: String, action: QueueAction) -> Vec<String> {
    let index = uris.iter().position(|id| id == &uri);
    match (action, index) {
        (QueueAction::Append, None) if uri.starts_with("content://media/") => uris.push(uri),
        (QueueAction::MoveEarlier, Some(i)) if i > 0 => uris.swap(i, i - 1),
        (QueueAction::Remove, Some(i)) => {
            uris.remove(i);
        }
        _ => {}
    }
    uris
}

#[cfg(test)]
mod edit_tests {
    use super::*;
    #[test]
    fn edits_preserve_identity_and_order() {
        let a = "content://media/a".to_string();
        let b = "content://media/b".to_string();
        let queue = edit_queue(vec![a.clone()], b.clone(), QueueAction::Append);
        assert_eq!(
            edit_queue(queue.clone(), b.clone(), QueueAction::Append),
            queue
        );
        let queue = edit_queue(queue, b.clone(), QueueAction::MoveEarlier);
        assert_eq!(queue, [b.clone(), a.clone()]);
        assert_eq!(edit_queue(queue, b, QueueAction::Remove), [a]);
    }
}
