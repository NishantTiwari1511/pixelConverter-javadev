# Image Pixel and Dot Pattern Converter

A polished Java desktop tool that converts PNG, JPG, and JPEG images into pixel-block or dot-pattern artwork. The app reads images from the `images/` folder, previews the original and converted versions side by side, and exports the result to `output/` using the original filename and format.

## Preview

<table>
  <tr>
    <th>Original image</th>
    <th>Converted output</th>
  </tr>
  <tr>
    <td><img src="images/pexels-marek-piwnicki-3907296-6068385.jpg" alt="Original landscape photo" width="420"></td>
    <td><img src="output/pexels-marek-piwnicki-3907296-6068385.jpg" alt="Dot pattern converted landscape photo" width="420"></td>
  </tr>
</table>

## Features

- Converts `.png`, `.jpg`, and `.jpeg` images.
- Preserves the original image format when exporting.
- Supports two visual styles: `Dot pattern` and `Pixel blocks`.
- Includes a Swing-based conversion viewer with before and after previews.
- Lets you adjust cell size and dot spacing before export.
- Supports single-image export, full-folder export, and command-line batch conversion.
- Uses only standard Java libraries, so no external dependencies are required.

## Folder Structure

```text
.
+-- converter.java
+-- images/
|   +-- pexels-marek-piwnicki-3907296-6068385.jpg
+-- output/
|   +-- pexels-marek-piwnicki-3907296-6068385.jpg
+-- README.md
```

## Requirements

- Java JDK 11 or newer
- `javac` and `java` available from the terminal

The project was verified with:

```powershell
javac converter.java
java converter --batch
```

## Run the Viewer

Compile the project:

```powershell
javac converter.java
```

Open the conversion viewer:

```powershell
java converter
```

In the viewer, select an image from `images/`, choose an effect, adjust the sliders, then export the selected image or the entire folder.

## Batch Convert

To convert every supported image in `images/` without opening the viewer:

```powershell
java converter --batch
```

Converted images are written to `output/` with the same filename and extension as the original.

## How It Works

The converter samples each image in small square cells. For pixel mode, every cell becomes a flat color block based on the average color inside that area. For dot mode, each cell becomes a colored dot, with darker areas receiving larger dots and lighter areas receiving smaller dots.

## Add More Images

Place more `.png`, `.jpg`, or `.jpeg` files inside `images/`, then run the viewer or batch command again. The exported files will appear in `output/`.
