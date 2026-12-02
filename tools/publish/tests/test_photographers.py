from __future__ import annotations

import json
from pathlib import Path

import pytest

from trailpublish.config import PublishConfig
from trailpublish.errors import PublishError
from trailpublish.photographers import publish_photographers
from trailpublish.store import MemoryStore, StoredObject

CONFIG = PublishConfig(
    aws_profile="test",
    aws_region="us-west-2",
    bucket="example-bucket",
    distribution_id="",
    cdn_base_url="",
    content_prefix="content/v1/",
)


def _workspace(tmp_path: Path, photo_id: str = "alishan") -> Path:
    folder = tmp_path / "assets"
    package = folder / "taiwan"
    package.mkdir(parents=True)
    (package / "metadata.json").write_text(
        json.dumps(
            {
                "packageId": "taiwan",
                "photos": [{"id": "alishan"}, {"id": "mianyue"}],
            }
        ),
        encoding="utf-8",
    )
    document = {
        "schemaVersion": 1,
        "version": 1,
        "photographers": [
            {
                "id": "photographer-001",
                "displayName": "Your Name",
                "specialties": ["Nature"],
                "coverPhoto": {"packageId": "taiwan", "photoId": photo_id},
                "links": [],
                "featuredPhotos": [
                    {"packageId": "taiwan", "photoId": photo_id},
                    {"packageId": "taiwan", "photoId": "mianyue"},
                ],
            }
        ],
    }
    path = folder / "photographers.json"
    path.write_text(json.dumps(document), encoding="utf-8")
    return path


def test_publish_writes_the_photographer_catalog_once(tmp_path: Path):
    path = _workspace(tmp_path)
    store = MemoryStore()
    preview = publish_photographers(path, store, CONFIG, dry_run=True)
    assert not preview.unchanged
    assert store.get("content/v1/photographers.json") is None
    written = publish_photographers(path, store, CONFIG, confirmed=True)
    assert written.written
    stored = json.loads(store.get("content/v1/photographers.json").body)
    assert stored["photographers"][0]["coverPhoto"]["photoId"] == "alishan"
    assert store.get("content/v1/photographers.json").cache_control.startswith("public, max-age=60")
    again = publish_photographers(path, store, CONFIG, confirmed=True)
    assert again.unchanged
    assert store.put_keys.count("content/v1/photographers.json") == 1


def test_unknown_photo_is_refused(tmp_path: Path):
    path = _workspace(tmp_path, photo_id="missing-ridge")
    with pytest.raises(PublishError, match="missing-ridge"):
        publish_photographers(path, MemoryStore(), CONFIG, dry_run=True)


class StaleRead(MemoryStore):
    """Hands back the etag it was shown, then changes the stored etag before the write."""

    stale: str | None = None

    def get(self, key: str):
        found = super().get(key)
        if found is None or self.stale is None or not key.endswith("photographers.json"):
            return found
        shown = self.stale
        self.stale = None
        self.objects[key].etag = '"someone-else"'
        return StoredObject(
            key=found.key,
            body=found.body,
            etag=shown,
            content_type=found.content_type,
            cache_control=found.cache_control,
            metadata=dict(found.metadata),
            content_length=found.content_length,
        )


def test_a_changed_etag_is_not_overwritten(tmp_path: Path):
    path = _workspace(tmp_path)
    store = StaleRead()
    publish_photographers(path, store, CONFIG, confirmed=True)
    store.stale = store.objects["content/v1/photographers.json"].etag
    document = json.loads(path.read_text(encoding="utf-8"))
    document["photographers"][0]["displayName"] = "A different name"
    path.write_text(json.dumps(document), encoding="utf-8")
    with pytest.raises(PublishError, match="changed"):
        publish_photographers(path, store, CONFIG, confirmed=True)
