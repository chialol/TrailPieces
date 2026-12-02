"""Publish the global photographer catalog beside catalog.json."""

from __future__ import annotations

import json
from dataclasses import dataclass
from pathlib import Path

from trailpublish import CATALOG_CACHE_CONTROL
from trailpublish.errors import PreconditionFailed, PublishError
from trailpublish.model import content_key, sha256_bytes, valid_id

PHOTOGRAPHERS_NAME = "photographers.json"
DEFAULT_PHOTOGRAPHER_ID = "photographer-001"
JSON_TYPE = "application/json"


@dataclass
class PhotographerReport:
    key: str
    ids: list[str]
    unchanged: bool = False
    written: bool = False
    message: str = ""

    def text(self) -> str:
        names = ", ".join(self.ids) if self.ids else "(none)"
        if self.unchanged:
            return f"{self.key} is already current. Photographers: {names}."
        if self.written:
            return f"Published {self.key}. Photographers: {names}."
        return f"Would publish {self.key}. Photographers: {names}."


def load_document(path: Path) -> dict:
    try:
        raw = json.loads(path.read_text(encoding="utf-8"))
    except FileNotFoundError as error:
        raise PublishError(f"Photographer catalog not found: {path}") from error
    except json.JSONDecodeError as error:
        raise PublishError(f"{path} is not valid JSON: {error}") from error
    if not isinstance(raw, dict):
        raise PublishError(f"{path} must be a JSON object")
    return raw


def validate_document(document: dict, packages_root: Path | None = None) -> None:
    errors = document_errors(document, packages_root)
    if errors:
        raise PublishError("Photographer catalog is not publishable:\n- " + "\n- ".join(errors))


def document_errors(document: dict, packages_root: Path | None = None) -> list[str]:
    errors: list[str] = []
    if document.get("schemaVersion") != 1:
        errors.append("schemaVersion must be 1.")
    people = document.get("photographers")
    if not isinstance(people, list) or not people:
        errors.append("photographers must be a non-empty list.")
        return errors
    known = photo_index(packages_root) if packages_root is not None else None
    seen: set[str] = set()
    for index, person in enumerate(people):
        if not isinstance(person, dict):
            errors.append(f"photographers[{index}] is not an object.")
            continue
        person_id = str(person.get("id", ""))
        if not valid_id(person_id):
            errors.append(f"Photographer id {person_id!r} is not stable.")
        elif person_id in seen:
            errors.append(f"Duplicate photographer id {person_id}.")
        seen.add(person_id)
        if not str(person.get("displayName", "")).strip():
            errors.append(f"Photographer {person_id or index} needs a displayName.")
        specialties = person.get("specialties", [])
        if not isinstance(specialties, list) or any(not isinstance(item, str) or not item.strip() for item in specialties):
            errors.append(f"Photographer {person_id} specialties must be a list of strings.")
        for label, value in (("coverPhoto", person.get("coverPhoto")),):
            if value is not None:
                errors.extend(_pointer_errors(person_id, label, value, known))
        featured = person.get("featuredPhotos", [])
        if not isinstance(featured, list):
            errors.append(f"Photographer {person_id} featuredPhotos must be a list.")
        else:
            for item in featured:
                errors.extend(_pointer_errors(person_id, "featuredPhotos", item, known))
        links = person.get("links", [])
        if not isinstance(links, list):
            errors.append(f"Photographer {person_id} links must be a list.")
        else:
            for item in links:
                if not isinstance(item, dict):
                    errors.append(f"Photographer {person_id} has a link that is not an object.")
                    continue
                url = str(item.get("url", ""))
                if not str(item.get("type", "")).strip() or not url.startswith("https://"):
                    errors.append(f"Photographer {person_id} links need a type and an https URL.")
    return errors


def photo_index(packages_root: Path) -> dict[str, str]:
    found: dict[str, str] = {}
    if not packages_root.is_dir():
        return found
    for folder in packages_root.iterdir():
        metadata = folder / "metadata.json"
        if not metadata.is_file():
            continue
        try:
            document = json.loads(metadata.read_text(encoding="utf-8"))
        except json.JSONDecodeError:
            continue
        if not isinstance(document, dict):
            continue
        package_id = document.get("packageId") or folder.name
        for photo in document.get("photos") or []:
            if isinstance(photo, dict) and isinstance(photo.get("id"), str):
                found[photo["id"]] = str(package_id)
    return found


def packages_root_for(path: Path) -> Path | None:
    parent = path.resolve().parent
    if parent.name == "assets":
        return parent
    return None


def publish_photographers(
    path: Path,
    store,
    config,
    *,
    dry_run: bool = False,
    confirmed: bool = False,
) -> PhotographerReport:
    document = load_document(path)
    validate_document(document, packages_root_for(path))
    body = canonical_bytes(document)
    key = content_key(config.content_prefix, PHOTOGRAPHERS_NAME)
    current = store.get(key)
    ids = [person["id"] for person in document["photographers"]]
    if current is not None:
        try:
            remote = json.loads(current.body)
        except json.JSONDecodeError:
            remote = None
        if remote == document:
            return PhotographerReport(key, ids, unchanged=True)
    if dry_run:
        return PhotographerReport(key, ids)
    if not confirmed:
        raise PublishError("Confirm the photographer catalog before writing it.")
    etag = None if current is None else current.etag
    kwargs = {
        "content_type": JSON_TYPE,
        "cache_control": CATALOG_CACHE_CONTROL,
        "metadata": {"sha256": sha256_bytes(body)},
    }
    try:
        if etag is None:
            store.put(key, body, if_none_match="*", **kwargs)
        else:
            store.put(key, body, if_match=etag, **kwargs)
    except PreconditionFailed as error:
        raise PublishError(
            "The photographer catalog changed since it was read. Nothing was overwritten."
        ) from error
    written = store.get(key)
    if written is None or json.loads(written.body) != document:
        raise PublishError("The photographer catalog was not readable after writing it.")
    return PhotographerReport(key, ids, written=True)


def canonical_bytes(document: dict) -> bytes:
    return (json.dumps(document, indent=2, ensure_ascii=False) + "\n").encode("utf-8")


def _pointer_errors(person_id: str, label: str, value, known: dict[str, str] | None) -> list[str]:
    if not isinstance(value, dict):
        return [f"Photographer {person_id} {label} must be an object."]
    package_id = str(value.get("packageId", ""))
    photo_id = str(value.get("photoId", ""))
    if not valid_id(package_id) or not valid_id(photo_id):
        return [f"Photographer {person_id} {label} needs a packageId and a photoId."]
    if known is None:
        return []
    owner = known.get(photo_id)
    if owner is None:
        return [f"Photo {photo_id} is not in a package under assets/."]
    if owner != package_id:
        return [f"Photo {photo_id} belongs to {owner}, not {package_id}."]
    return []
