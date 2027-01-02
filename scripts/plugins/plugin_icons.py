"""从主应用的 Android 图标母版生成带分类角标的插件资源。"""

from pathlib import Path
import re
import struct
import xml.etree.ElementTree as ET

from catalog import require


BRAND = Path(__file__).resolve().parents[2] / "assets/branding"
ANDROID = "http://schemas.android.com/apk/res/android"
VECTOR = f"""<vector xmlns:android="{ANDROID}" xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">"""
DENSITIES = {"mdpi": 108, "hdpi": 162, "xhdpi": 216, "xxhdpi": 324, "xxxhdpi": 432}

# 108dp 原画布。圆心 (66.5, 72) 距画布中心 21.915dp，加外圈 11dp 仍在半径 33dp 内。
# 外圈逆时针，与单色层的顺时针矩形组成挖空裁切区，保留字形内的透明负形。
OUTER = "M55.5 72a11 11 0 1 0 22 0a11 11 0 1 0 -22 0Z"
DISC = "M56.5 72a10 10 0 1 0 20 0a10 10 0 1 0 -20 0Z"

# 圆角实心剪影。每一枚只保留小尺寸下用于辨认的轮廓，彩色和主题图标共用同一条镂空路径。
BADGES = {
    # 经纬网
    "network": ("#9FD3FF",
                "M59.2 72a7.3 7.3 0 1 0 14.6 0a7.3 7.3 0 1 0 -14.6 0Z"
                "M61.1 71.1Q61.5 68.4 63.8 67.2Q63 69 62.9 71.1Z"
                "M64.6 71.1Q64.8 68 66.5 66.4Q68.2 68 68.4 71.1Z"
                "M70.1 71.1Q70 69 69.2 67.2Q71.5 68.4 71.9 71.1Z"
                "M61.1 72.9Q61.5 75.6 63.8 76.8Q63 75 62.9 72.9Z"
                "M64.6 72.9Q64.8 76 66.5 77.6Q68.2 76 68.4 72.9Z"
                "M70.1 72.9Q70 75 69.2 76.8Q71.5 75.6 71.9 72.9Z"),
    # 折角文档
    "office": ("#94E6D3",
               "M61 67Q61 65 63 65H67.2Q68 65 68.6 65.6L71.4 68.4Q72 69 72 69.8"
               "V77Q72 79 70 79H63Q61 79 61 77Z"
               "M67 66.6V69Q67 70 68 70H70.4Z"
               "M64 71.5H69a.8 .8 0 0 1 0 1.6H64a.8 .8 0 0 1 0 -1.6Z"
               "M64 74.8H67a.8 .8 0 0 1 0 1.6H64a.8 .8 0 0 1 0 -1.6Z"),
    # 锥形瓶
    "science": ("#FDE0A4",
                "M63.5 65H69.5a1 1 0 0 1 0 2H69V70L73 76Q74.6 79 71 79H62"
                "Q58.4 79 60 76L64 70V67H63.5a1 1 0 0 1 0 -2Z"
                "M65.9 67V70.5L64.1 73.2H68.9L67.1 70.5V67Z"),
    # 终端提示符
    "developer": ("#C6B2FF",
                  "M60.1 69a1.31 1.31 0 0 1 1.8 -1.9L66.3 71.1Q67.3 72 66.3 72.9L61.9 76.9"
                  "a1.31 1.31 0 0 1 -1.8 -1.9L63.4 72Z"
                  "M67.8 74.7H72a1.2 1.2 0 0 1 0 2.4H67.8a1.2 1.2 0 0 1 0 -2.4Z"),
}
PUZZLE = ("#DAE7FB",
          "M60 68.5Q60 67 61.5 67H63.5a2.2 2.2 0 1 1 4.4 0H70Q71.5 67 71.5 68.5V70.5"
          "a2.2 2.2 0 1 1 0 4.4V77Q71.5 78.5 70 78.5H68a2.25 2.25 0 1 0 -4.5 0H61.5"
          "Q60 78.5 60 77V75a2.25 2.25 0 1 0 0 -4.5Z")


def _layer(name, group):
    master = ET.parse(BRAND / name)
    require(master.getroot().get("viewBox") == "0 0 108 108", "图标母版画布不符")
    layer = master.find(f"./{{*}}g[@id='{group}']")
    require(layer is not None and len(layer) == 1 and layer[0].tag == "{http://www.w3.org/2000/svg}path"
            and set(layer[0].attrib) == {"d", "fill"}
            and re.fullmatch(r"[MmLlHhVvCcQqAaZz0-9 .,\-]+", layer[0].get("d")), "图标母版路径不符")
    return master, layer[0].get("d"), layer[0].get("fill")


def _background():
    master, path, fill = _layer("infinity-dots-master.svg", "background")
    gradient = master.find("./{*}defs/{*}radialGradient[@id='bg']")
    require(fill == "url(#bg)" and gradient is not None and len(gradient) >= 2
            and gradient.get("gradientUnits") == "userSpaceOnUse", "图标背景须使用母版径向渐变")
    radial = ET.Element("gradient", {"android:type": "radial", "android:centerX": gradient.attrib["cx"],
                                     "android:centerY": gradient.attrib["cy"], "android:gradientRadius": gradient.attrib["r"]})
    for stop in gradient:
        color = stop.attrib["stop-color"]
        require(stop.get("stop-opacity") == "1" and re.fullmatch("#[0-9A-F]{6}", color), "背景色标须不透明")
        ET.SubElement(radial, "item", {"android:offset": stop.attrib["offset"], "android:color": "#FF" + color[1:]})
    return f"""{VECTOR}
    <path android:pathData="{path}">
        <aapt:attr name="android:fillColor">{ET.tostring(radial, encoding="unicode")}</aapt:attr>
    </path>
</vector>"""


def write_resources(res, plugin_id):
    """写入独立临时资源目录，供 aapt2 编译。插件 ID 只参与固定字形查表。"""
    drawable = res / "drawable"
    drawable.mkdir(parents=True)
    (drawable / "ic_launcher_background.xml").write_text(_background(), encoding="utf-8")
    for density, size in DENSITIES.items():
        png = (BRAND / "launcher-foreground" / f"{density}.png").read_bytes()
        require(png.startswith(b"\x89PNG\r\n\x1a\n\x00\x00\x00\rIHDR" + struct.pack(">IIBB", size, size, 8, 6)),
                "主图标前景须为对应密度的 RGBA 位图")
        folder = res / f"drawable-{density}"
        folder.mkdir()
        (folder / "ic_launcher_foreground.png").write_bytes(png)

    color, glyph = BADGES.get(plugin_id, PUZZLE)
    badge = f'<path android:fillType="evenOdd" android:pathData="{DISC}{glyph}"'
    (drawable / "ic_plugin_badge.xml").write_text(f"""{VECTOR}
    <path android:pathData="{OUTER}" android:fillColor="#0B0F26" />
    {badge} android:fillColor="{color}" />
</vector>""", encoding="utf-8")
    (drawable / "ic_plugin_foreground.xml").write_text(f"""<layer-list xmlns:android="{ANDROID}">
    <item android:drawable="@drawable/ic_launcher_foreground" />
    <item android:drawable="@drawable/ic_plugin_badge" />
</layer-list>""", encoding="utf-8")

    _, path, ink = _layer("infinity-dots-monochrome.svg", "foreground")
    require(ink == "#000000", "主题图标须为纯黑剪影")
    (drawable / "ic_plugin_monochrome.xml").write_text(f"""{VECTOR}
    <group>
        <clip-path android:pathData="M0 0H108V108H0Z{OUTER}" />
        <path android:pathData="{path}" android:fillColor="{ink}" />
    </group>
    {badge} android:fillColor="{ink}" />
</vector>""", encoding="utf-8")

    for api in (26, 33):
        folder = res / f"mipmap-anydpi-v{api}"
        folder.mkdir()
        mono = '<monochrome android:drawable="@drawable/ic_plugin_monochrome" />' if api == 33 else ""
        for name in ("ic_launcher", "ic_launcher_round"):
            (folder / f"{name}.xml").write_text(f"""<adaptive-icon xmlns:android="{ANDROID}">
    <background android:drawable="@drawable/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_plugin_foreground" />
    {mono}
</adaptive-icon>""", encoding="utf-8")
