"""Approved moods, sceneries, and trails from the bundled catalog and published packages.

This is a local view. It does not read S3. A package contributes only after a
successful publish writes published.json beside it. A later draft of metadata.json
does not change the shared definitions.
"""

from __future__ import annotations

import json
from dataclasses import dataclass, field
from pathlib import Path

from trailpublish.model import (
    catalog_dir,
    classification,
    content_key,
    dump_json,
    load_json,
    mood_signature,
    repo_root,
    scenery_signature,
    trail_signature,
)


@dataclass
class Registry:
    moods: dict[str, dict] = field(default_factory=dict)
    sceneries: dict[str, dict] = field(default_factory=dict)
    trails: dict[str, dict] = field(default_factory=dict)
    conflicts: list[str] = field(default_factory=list)
    conflict_moods: set[str] = field(default_factory=set)
    conflict_sceneries: set[str] = field(default_factory=set)
    conflict_trails: set[str] = field(default_factory=set)

    def mood_list(self) -> list[dict]:
        return [_public_mood(item) for item in self.moods.values()]

    def scenery_list(self) -> list[dict]:
        return [_public_scenery(item) for item in self.sceneries.values()]

    def trail_list(self) -> list[dict]:
        return [_public_trail(item) for item in self.trails.values()]


def assemble_registry(root: Path | None = None, prior: dict | None = None) -> Registry:
    root = root or repo_root()
    registry = Registry()
    catalog = catalog_dir(root)
    if (catalog / "moods.json").is_file():
        for item in load_json(catalog / "moods.json").get("moods") or []:
            _add_mood(registry, item, "bundled catalog")
    if (catalog / "sceneries.json").is_file():
        for item in load_json(catalog / "sceneries.json").get("sceneries") or []:
            _add_scenery(registry, item, "bundled catalog")
    if (catalog / "trails.json").is_file():
        for item in load_json(catalog / "trails.json").get("trails") or []:
            _add_trail(registry, item, "bundled", "bundled catalog")
    if isinstance(prior, dict):
        merge_exported(registry, prior, "catalog registry")
    assets = root / "assets"
    if assets.is_dir():
        for package_dir in sorted(path for path in assets.iterdir() if path.is_dir()):
            snapshot = package_dir / "published.json"
            if not snapshot.is_file():
                continue
            published = load_json(snapshot)
            if not isinstance(published, dict):
                continue
            source = package_dir.name
            for item in published.get("moods") or []:
                _add_mood(registry, item, source)
            for item in published.get("sceneries") or []:
                _add_scenery(registry, item, source)
            for item in published.get("trails") or []:
                _add_trail(registry, item, source, source)
    return registry


def contribute_package(registry: Registry, package_id: str, metadata: dict, source: str) -> None:
    for item in metadata.get("moods") or []:
        _add_mood(registry, item, source)
    for item in metadata.get("sceneries") or []:
        _add_scenery(registry, item, source)
    for item in metadata.get("trails") or []:
        _add_trail(registry, item, package_id, source)


def merge_exported(registry: Registry, document: dict, source: str) -> None:
    for item in document.get("moods") or []:
        _add_mood(registry, item, source)
    for item in document.get("sceneries") or []:
        _add_scenery(registry, item, source)
    for trail in document.get("trails") or []:
        if not isinstance(trail, dict):
            continue
        memberships = trail.get("memberships")
        if isinstance(memberships, list) and memberships:
            for membership in memberships:
                if not isinstance(membership, dict):
                    continue
                _add_trail(
                    registry,
                    {**trail, "photoIds": membership.get("photoIds") or []},
                    str(membership.get("packageId") or source),
                    source,
                )
        else:
            _add_trail(registry, trail, str(trail.get("packageId") or source), source)


def refresh_membership(document: dict, package_id: str, metadata: dict) -> dict:
    """Replace one package's trail membership inside an existing registry document.

    Definitions that no longer appear in that package stay. Another package's membership stays.
    """
    registry = Registry()
    merge_exported(registry, document, "catalog registry")
    contribute_package(registry, package_id, metadata, package_id)
    return export_registry(registry)


def export_registry(registry: Registry) -> dict:
    return {
        "schemaVersion": 1,
        "moods": registry.mood_list(),
        "sceneries": registry.scenery_list(),
        "trails": [
            {
                "id": item["id"],
                "title": item.get("title", ""),
                "summary": item.get("summary", ""),
                "story": item.get("story", ""),
                "memberships": list(item.get("memberships") or []),
            }
            for item in registry.trails.values()
        ],
    }


def semantic_warnings(registry: Registry) -> list[str]:
    found = []
    found.extend(_same_text(registry.moods, "Mood"))
    found.extend(_same_text(registry.sceneries, "Scenery"))
    return found


def load_prior_registry() -> tuple[dict | None, list[str]]:
    """Read the cumulative registry from the published catalog, when config is present.

    A missing config or a failed read leaves the local bundled and published files in use.
    """
    try:
        from trailpublish.config import load_config, resolve_config_path
        from trailpublish.publishing import read_catalog
        from trailpublish.store import open_s3_store

        config = load_config(resolve_config_path(None))
        store = open_s3_store(config)
        catalog, _etag = read_catalog(store, config)
    except Exception as error:
        return None, [f"Remote registry was not read ({error}). Local definitions are still included."]
    embedded = catalog.get("registry")
    if isinstance(embedded, dict):
        return embedded, []
    built = Registry()
    for entry in catalog.get("packages") or []:
        if not isinstance(entry, dict) or not isinstance(entry.get("metadata"), str):
            continue
        stored = store.get(content_key(config.content_prefix, entry["metadata"]))
        if stored is None:
            continue
        try:
            document = json.loads(stored.body)
        except json.JSONDecodeError:
            continue
        contribute_package(built, str(entry.get("id") or "remote"), document.get("editorial") or {}, str(entry.get("id")))
    if not built.moods and not built.sceneries and not built.trails:
        return None, []
    return export_registry(built), []


def _same_text(items: dict[str, dict], kind: str) -> list[str]:
    by_title: dict[str, str] = {}
    by_summary: dict[str, str] = {}
    found = []
    for item in items.values():
        item_id = str(item.get("id") or "")
        title = _norm(item.get("title"))
        summary = _norm(item.get("summary"))
        if title and title in by_title and by_title[title] != item_id:
            found.append(
                f"{kind} {item_id} and {by_title[title]} have the same title. They were not merged."
            )
        elif title:
            by_title[title] = item_id
        if summary and summary in by_summary and by_summary[summary] != item_id:
            found.append(
                f"{kind} {item_id} and {by_summary[summary]} use the same summary. They were not merged."
            )
        elif summary:
            by_summary[summary] = item_id
    return found


def _norm(value) -> str:
    text = str(value or "").casefold()
    return "".join(character for character in text if character.isalnum())


def mark_published(folder: Path, release: str) -> None:
    """Record the definitions that just shipped. Draft edits stay in metadata.json."""
    folder = folder.resolve()
    metadata = load_json(folder / "metadata.json")
    snapshot = {
        "release": str(release),
        "moods": [classification(item, scenery=False) for item in metadata.get("moods") or [] if isinstance(item, dict)],
        "sceneries": [classification(item, scenery=True) for item in metadata.get("sceneries") or [] if isinstance(item, dict)],
        "trails": [_public_trail(item) for item in metadata.get("trails") or [] if isinstance(item, dict)],
    }
    (folder / "published.json").write_bytes(dump_json(snapshot))
    package_path = folder / "package.json"
    package = load_json(package_path)
    package["publishedRelease"] = str(release)
    package_path.write_bytes(dump_json(package))


def _add_mood(registry: Registry, item: dict, source: str) -> None:
    if not isinstance(item, dict) or not item.get("id"):
        return
    current = registry.moods.get(item["id"])
    if current is None:
        registry.moods[item["id"]] = classification(item, scenery=False)
        return
    if mood_signature(current) != mood_signature(item):
        registry.conflict_moods.add(item["id"])
        registry.conflicts.append(f"Mood {item['id']} from {source} conflicts with the approved definition.")


def _add_scenery(registry: Registry, item: dict, source: str) -> None:
    if not isinstance(item, dict) or not item.get("id"):
        return
    current = registry.sceneries.get(item["id"])
    if current is None:
        registry.sceneries[item["id"]] = classification(item, scenery=True)
        return
    if scenery_signature(current) != scenery_signature(item):
        registry.conflict_sceneries.add(item["id"])
        registry.conflicts.append(f"Scenery {item['id']} from {source} conflicts with the approved definition.")


def _add_trail(registry: Registry, item: dict, package_id: str, source: str) -> None:
    if not isinstance(item, dict) or not item.get("id"):
        return
    membership = {
        "packageId": package_id,
        "photoIds": [photo_id for photo_id in item.get("photoIds") or [] if isinstance(photo_id, str)],
    }
    current = registry.trails.get(item["id"])
    if current is None:
        stored = {
            "id": item["id"],
            "title": item.get("title", ""),
            "summary": item.get("summary", ""),
            "story": item.get("story", ""),
            "memberships": [membership],
        }
        registry.trails[item["id"]] = stored
        return
    if trail_signature(current) != trail_signature(item):
        registry.conflict_trails.add(item["id"])
        registry.conflicts.append(f"Trail {item['id']} from {source} conflicts with the approved wording.")
    kept = [entry for entry in current.get("memberships") or [] if entry.get("packageId") != package_id]
    kept.append(membership)
    current["memberships"] = kept


def _public_mood(item: dict) -> dict:
    return classification(item, scenery=False)


def _public_scenery(item: dict) -> dict:
    return classification(item, scenery=True)


def _public_trail(item: dict) -> dict:
    return {
        "id": item.get("id"),
        "title": item.get("title", ""),
        "summary": item.get("summary", ""),
        "story": item.get("story", ""),
        "photoIds": [photo_id for photo_id in item.get("photoIds") or [] if isinstance(photo_id, str)],
    }
