from __future__ import annotations

import json
from pathlib import Path

from trailpublish.model import repo_root
from trailpublish.registry import (
    Registry,
    _add_trail,
    assemble_registry,
    contribute_package,
    export_registry,
    refresh_membership,
    semantic_warnings,
)
from trailpublish.validate import local_issues


def _published(folder: Path, payload: dict) -> None:
    folder.mkdir(parents=True, exist_ok=True)
    (folder / "published.json").write_text(json.dumps(payload), encoding="utf-8")


def _mood(item_id: str, title: str, summary: str) -> dict:
    return {"id": item_id, "title": title, "summary": summary}


def _trail(item_id: str, photo_ids: list[str]) -> dict:
    return {
        "id": item_id,
        "title": item_id.replace("-", " ").title(),
        "summary": "A shared trail.",
        "story": "",
        "photoIds": photo_ids,
    }


def test_live_registry_unions_bundled_catalog_and_taiwan():
    registry = assemble_registry()
    assert {"quiet", "open", "wild", "misty"} <= set(registry.moods)
    assert {"meadow", "forest", "alpine", "waterfall", "canyon", "railway"} <= set(registry.sceneries)
    assert {
        "obsidian",
        "tamolitch",
        "mckenzie",
        "columbia",
        "silverfalls",
        "smithrock",
        "mianyue-line",
    } <= set(registry.trails)
    memberships = registry.trails["mianyue-line"]["memberships"]
    assert memberships == [{
        "packageId": "taiwan",
        "photoIds": ["mianyue", "mianyue2", "mianyue3", "mianyue4", "mianyue5", "mianyue6", "mianyue7"],
    }]
    assert (repo_root() / "shared" / "catalog" / "moods.json").is_file()


def test_draft_metadata_is_not_the_registry(tmp_path: Path, monkeypatch):
    monkeypatch.setattr("trailpublish.model.repo_root", lambda: tmp_path)
    monkeypatch.setattr("trailpublish.registry.repo_root", lambda: tmp_path)
    draft = tmp_path / "assets" / "cedar"
    draft.mkdir(parents=True)
    (draft / "metadata.json").write_text(
        json.dumps({"moods": [_mood("foggy", "Foggy", "Low cloud softens the distance.")]}),
        encoding="utf-8",
    )
    registry = assemble_registry()
    assert "foggy" not in registry.moods


def test_updating_a_package_replaces_its_membership(tmp_path: Path, monkeypatch):
    monkeypatch.setattr("trailpublish.model.repo_root", lambda: tmp_path)
    monkeypatch.setattr("trailpublish.registry.repo_root", lambda: tmp_path)
    _published(
        tmp_path / "assets" / "taiwan",
        {"moods": [_mood("misty", "Misty", "Soft light.")], "sceneries": [], "trails": [_trail("mianyue-line", ["mianyue"])]},
    )
    _published(
        tmp_path / "assets" / "taiwan",
        {
            "moods": [_mood("misty", "Misty", "Soft light.")],
            "sceneries": [],
            "trails": [_trail("mianyue-line", ["mianyue", "mianyue2"])],
        },
    )
    registry = assemble_registry()
    assert registry.trails["mianyue-line"]["memberships"] == [
        {"packageId": "taiwan", "photoIds": ["mianyue", "mianyue2"]}
    ]


def test_two_packages_share_a_trail_id(tmp_path: Path, monkeypatch):
    monkeypatch.setattr("trailpublish.model.repo_root", lambda: tmp_path)
    monkeypatch.setattr("trailpublish.registry.repo_root", lambda: tmp_path)
    trail = _trail("mianyue-line", ["mianyue"])
    _published(tmp_path / "assets" / "taiwan", {"moods": [], "sceneries": [], "trails": [trail]})
    other = _trail("mianyue-line", ["switchback"])
    _published(tmp_path / "assets" / "alishan", {"moods": [], "sceneries": [], "trails": [other]})
    registry = assemble_registry()
    memberships = registry.trails["mianyue-line"]["memberships"]
    assert {item["packageId"]: item["photoIds"] for item in memberships} == {
        "taiwan": ["mianyue"],
        "alishan": ["switchback"],
    }
    assert not registry.conflict_trails


def test_same_id_with_different_wording_is_a_conflict(tmp_path: Path, monkeypatch):
    monkeypatch.setattr("trailpublish.model.repo_root", lambda: tmp_path)
    monkeypatch.setattr("trailpublish.registry.repo_root", lambda: tmp_path)
    _published(
        tmp_path / "assets" / "taiwan",
        {"moods": [_mood("misty", "Misty", "Soft light.")], "sceneries": [], "trails": []},
    )
    _published(
        tmp_path / "assets" / "coast",
        {"moods": [_mood("misty", "Misty", "A different sentence.")], "sceneries": [], "trails": []},
    )
    registry = assemble_registry()
    assert "misty" in registry.conflict_moods
    assert registry.moods["misty"]["summary"] in {"Soft light.", "A different sentence."}


def test_semantic_duplicate_warns_and_does_not_merge():
    registry = Registry()
    registry.moods["misty"] = _mood("misty", "Misty", "Soft light and forms fading into mist.")
    registry.moods["foggy"] = _mood("foggy", "Foggy", "Soft light and forms fading into mist.")
    warnings = semantic_warnings(registry)
    assert any("same summary" in message and "not merged" in message for message in warnings)
    assert set(registry.moods) == {"misty", "foggy"}


def test_distinct_wording_is_not_a_semantic_warning():
    registry = Registry()
    registry.moods["misty"] = _mood("misty", "Misty", "Soft light and forms fading into mist.")
    registry.moods["foggy"] = _mood("foggy", "Foggy", "Dense fog hides the far ridge.")
    assert semantic_warnings(registry) == []


def test_prior_registry_keeps_a_definition_with_no_active_package(tmp_path: Path, monkeypatch):
    monkeypatch.setattr("trailpublish.model.repo_root", lambda: tmp_path)
    monkeypatch.setattr("trailpublish.registry.repo_root", lambda: tmp_path)
    prior = {
        "moods": [_mood("misty", "Misty", "Soft light.")],
        "sceneries": [],
        "trails": [
            {
                "id": "mianyue-line",
                "title": "Mianyue Line",
                "summary": "A former logging railway.",
                "story": "",
                "memberships": [{"packageId": "taiwan", "photoIds": ["mianyue"]}],
            }
        ],
    }
    registry = assemble_registry(prior=prior)
    assert registry.moods["misty"]["summary"] == "Soft light."
    assert registry.trails["mianyue-line"]["memberships"][0]["packageId"] == "taiwan"


def test_refresh_membership_keeps_unrelated_definitions():
    document = export_registry(assemble_registry())
    updated = refresh_membership(
        document,
        "taiwan",
        {"trails": [_trail("mianyue-line", ["mianyue", "mianyue2"])]},
    )
    trails = {item["id"]: item for item in updated["trails"]}
    assert {item["packageId"]: item["photoIds"] for item in trails["mianyue-line"]["memberships"]}["taiwan"] == [
        "mianyue",
        "mianyue2",
    ]
    assert "obsidian" in trails
    assert {item["id"] for item in updated["moods"]} >= {"quiet", "open", "wild", "misty"}


def test_repeated_add_does_not_duplicate_a_membership():
    registry = Registry()
    _add_trail(registry, _trail("mianyue-line", ["mianyue"]), "taiwan", "taiwan")
    _add_trail(registry, _trail("mianyue-line", ["mianyue"]), "taiwan", "taiwan")
    assert registry.trails["mianyue-line"]["memberships"] == [
        {"packageId": "taiwan", "photoIds": ["mianyue"]}
    ]


def test_package_validation_does_not_require_the_global_registry(tmp_path: Path):
    photo = tmp_path / "photos"
    photo.mkdir()
    from PIL import Image

    Image.new("RGB", (32, 24), (10, 40, 20)).save(photo / "one.jpg", format="JPEG")
    from trailpublish.workspace import PrepareOptions, prepare

    prepare(
        tmp_path,
        PrepareOptions(
            package_id="cedar",
            title="Cedar",
            description="A package.",
            set_details=True,
        ),
    )
    metadata = json.loads((tmp_path / "metadata.json").read_text(encoding="utf-8"))
    metadata["photos"][0]["title"] = "One"
    metadata["photos"][0]["sceneryId"] = "forest"
    metadata["photos"][0]["moodIds"] = ["quiet"]
    metadata["photos"][0]["blurb"] = "Fir trunks."
    (tmp_path / "metadata.json").write_text(json.dumps(metadata), encoding="utf-8")
    issues = local_issues(tmp_path)
    assert not any(issue.level == "error" for issue in issues)
    stored = json.loads((tmp_path / "metadata.json").read_text(encoding="utf-8"))
    assert "misty" not in {item["id"] for item in stored["moods"]}
    assert stored["trails"] == []


def test_contribute_then_export_round_trip():
    registry = Registry()
    contribute_package(
        registry,
        "taiwan",
        {"moods": [_mood("misty", "Misty", "Soft light.")], "trails": [_trail("mianyue-line", ["mianyue"])]},
        "taiwan",
    )
    exported = export_registry(registry)
    again = Registry()
    from trailpublish.registry import merge_exported

    merge_exported(again, exported, "catalog registry")
    assert again.moods["misty"]["title"] == "Misty"
    assert again.trails["mianyue-line"]["memberships"] == [
        {"packageId": "taiwan", "photoIds": ["mianyue"]}
    ]
