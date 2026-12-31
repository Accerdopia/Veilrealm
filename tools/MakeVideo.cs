using System;
using System.Collections.Generic;
using System.Drawing;
using System.Drawing.Imaging;
using System.IO;
using System.Linq;
using System.Runtime.InteropServices;
using System.Threading;
using System.Threading.Tasks;
using Windows.Foundation;
using Windows.Media.Core;
using Windows.Media.MediaProperties;
using Windows.Media.Transcoding;
using Windows.Storage;
using Windows.Storage.Streams;

// Turns folders of pictures named after their millisecond (0012345.jpg) into one MP4, with what Windows already has:
// MakeVideo.exe out.mp4 megabits folder [folder ...]
static class MakeVideo {
    static readonly List<KeyValuePair<string, long>> frames = new List<KeyValuePair<string, long>>();
    static int next;

    // MakeVideo.exe --look video.mp4 out-prefix second [second ...]: takes pictures out of a video, to check it
    static int Look(string[] args) {
        var clip = Wait(Windows.Media.Editing.MediaClip.CreateFromFileAsync(Wait(StorageFile.GetFileFromPathAsync(Path.GetFullPath(args[1])))));
        var all = new Windows.Media.Editing.MediaComposition();
        all.Clips.Add(clip);
        Console.WriteLine("length " + clip.OriginalDuration);
        foreach (string second in args.Skip(3)) {
            var image = Wait(all.GetThumbnailAsync(TimeSpan.FromSeconds(int.Parse(second)), 1280, 720, Windows.Media.Editing.VideoFramePrecision.NearestFrame));
            var reader = new DataReader(image.GetInputStreamAt(0));
            var load = reader.LoadAsync((uint) image.Size);
            while (load.Status == AsyncStatus.Started) Thread.Sleep(5);
            var bytes = new byte[image.Size];
            reader.ReadBytes(bytes);
            File.WriteAllBytes(args[2] + second.PadLeft(4, (char) 48) + ".jpg", bytes);
        }
        return 0;
    }

    static int Main(string[] args) {
        if (args[0] == "--look") return Look(args);
        long offset = 0;
        foreach (string folder in args.Skip(2)) {
            long last = 0;
            foreach (string f in Directory.GetFiles(folder, "*.jpg").OrderBy(f => f, StringComparer.Ordinal)) {
                last = long.Parse(Path.GetFileNameWithoutExtension(f));
                frames.Add(new KeyValuePair<string, long>(f, offset + last));
            }
            offset += last + 50;
        }
        try {
            Run(Path.GetFullPath(args[0]), uint.Parse(args[1]) * 1000000);
        } catch (Exception e) {
            Console.WriteLine(e);
            return 1;
        }
        Console.WriteLine(args[0] + ": " + frames.Count + " pictures, " + frames.Last().Value / 1000 + " s, " + new FileInfo(args[0]).Length / 1048576 + " MB");
        return 0;
    }

    static void Run(string path, uint bits) {
        int w, h;
        using (var first = new Bitmap(frames[0].Key)) { w = first.Width; h = first.Height; }
        var kind = VideoEncodingProperties.CreateUncompressed(MediaEncodingSubtypes.Nv12, (uint) w, (uint) h);
        kind.FrameRate.Numerator = 20;
        kind.FrameRate.Denominator = 1;
        var source = new MediaStreamSource(new VideoStreamDescriptor(kind)) { BufferTime = TimeSpan.Zero, Duration = TimeSpan.FromMilliseconds(frames.Last().Value + 50) };
        source.Starting += (o, e) => e.Request.SetActualStartPosition(TimeSpan.Zero);
        source.SampleRequested += (o, e) => {
            if (next >= frames.Count) return;
            var f = frames[next++];
            long until = next < frames.Count ? frames[next].Value : f.Value + 50;
            var sample = MediaStreamSample.CreateFromBuffer(Wrap(Nv12(f.Key, w, h)), TimeSpan.FromMilliseconds(f.Value));
            sample.Duration = TimeSpan.FromMilliseconds(Math.Max(1, until - f.Value));
            e.Request.Sample = sample;
        };
        var profile = MediaEncodingProfile.CreateMp4(VideoEncodingQuality.HD720p);
        profile.Audio = null;
        profile.Video.Width = (uint) w;
        profile.Video.Height = (uint) h;
        profile.Video.Bitrate = bits;
        profile.Video.FrameRate.Numerator = 20;
        profile.Video.FrameRate.Denominator = 1;
        var folder = Wait(StorageFolder.GetFolderFromPathAsync(Path.GetDirectoryName(path)));
        var file = Wait(folder.CreateFileAsync(Path.GetFileName(path), CreationCollisionOption.ReplaceExisting));
        using (var stream = Wait(file.OpenAsync(FileAccessMode.ReadWrite))) {
            var work = Wait(new MediaTranscoder { HardwareAccelerationEnabled = true }.PrepareMediaStreamSourceTranscodeAsync(source, stream, profile));
            if (!work.CanTranscode) throw new Exception("cannot: " + work.FailureReason);
            var run = work.TranscodeAsync();
            while (run.Status == AsyncStatus.Started) Thread.Sleep(20);
            if (run.Status == AsyncStatus.Error) throw run.ErrorCode;
        }
    }

    static T Wait<T>(IAsyncOperation<T> work) {
        while (work.Status == AsyncStatus.Started) Thread.Sleep(5);
        return work.GetResults();
    }

    static IBuffer Wrap(byte[] bytes) {
        var writer = new DataWriter();
        writer.WriteBytes(bytes);
        return writer.DetachBuffer();
    }

    static byte[] Nv12(string file, int w, int h) {
        var rgb = new byte[w * h * 4];
        using (var image = new Bitmap(file)) {
            var data = image.LockBits(new Rectangle(0, 0, w, h), ImageLockMode.ReadOnly, PixelFormat.Format32bppRgb);
            Marshal.Copy(data.Scan0, rgb, 0, rgb.Length);
            image.UnlockBits(data);
        }
        var yuv = new byte[w * h * 3 / 2];
        Parallel.For(0, h / 2, row => {
            for (int y = row * 2; y < row * 2 + 2; y++) for (int x = 0; x < w; x++) {
                int i = (y * w + x) * 4;
                yuv[y * w + x] = (byte) (16 + (47 * rgb[i + 2] + 157 * rgb[i + 1] + 16 * rgb[i] + 128 >> 8)); // BT.709
            }
            for (int x = 0; x < w; x += 2) {
                int i = (row * 2 * w + x) * 4, d = i + w * 4;
                int b = rgb[i] + rgb[i + 4] + rgb[d] + rgb[d + 4], g = rgb[i + 1] + rgb[i + 5] + rgb[d + 1] + rgb[d + 5], r = rgb[i + 2] + rgb[i + 6] + rgb[d + 2] + rgb[d + 6];
                int o = w * h + row * w + x;
                yuv[o] = (byte) (128 + ((-26 * r - 87 * g + 112 * b) / 4 + 128 >> 8));
                yuv[o + 1] = (byte) (128 + ((112 * r - 102 * g - 10 * b) / 4 + 128 >> 8));
            }
        });
        return yuv;
    }
}