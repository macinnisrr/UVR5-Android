package com.example.audio

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.StemBassColor
import com.example.ui.theme.StemCrowdColor
import com.example.ui.theme.StemDrumsColor
import com.example.ui.theme.StemGuitarColor
import com.example.ui.theme.StemInstrumentalColor
import com.example.ui.theme.StemNoiseColor
import com.example.ui.theme.StemOtherColor
import com.example.ui.theme.StemPianoColor
import com.example.ui.theme.StemResidualColor
import com.example.ui.theme.StemReverbColor
import com.example.ui.theme.StemVocalsColor
import com.example.ui.theme.StemWindColor

enum class ModelArchitecture(val label: String) {
    MDX_NET("MDX-Net"),
    ROFORMER("RoFormer / MDX23C"),
    DEMUCS("Demucs"),
    VR_ARCH("VR Arch"),
    ENSEMBLE("Ensemble"),
    CUSTOM("Custom")
}

/**
 * On-device STFT DSP kernel used to execute each UVR5 model profile offline.
 */
enum class DspAlgorithmKind {
    VOCAL_MS_BALANCED,
    VOCAL_MS_SHARP,
    KARAOKE_CUT,
    ENSEMBLE_FUSION,
    DEREVERB_DECAY,
    DENOISE_FLOOR,
    CROWD_DIFFUSE,
    WIND_LEAD_BAND,
    SINGLE_DRUMS_FOCUS,
    SINGLE_BASS_FOCUS,
    SINGLE_OTHER_FOCUS,
    FOUR_STEM_SPLIT,
    SIX_STEM_SPLIT
}

enum class StemRole(val key: String, val label: String, val color: Color) {
    VOCALS("vocals", "Vocals", StemVocalsColor),
    INSTRUMENTAL("instrumental", "Instrumental", StemInstrumentalColor),
    DRUMS("drums", "Drums", StemDrumsColor),
    BASS("bass", "Bass", StemBassColor),
    GUITAR("guitar", "Guitar", StemGuitarColor),
    PIANO("piano", "Piano", StemPianoColor),
    OTHER("other", "Other", StemOtherColor),
    DRY("dry", "Dry Signal", StemVocalsColor),
    REVERB("reverb", "Reverb / Echo", StemReverbColor),
    NOISE("noise", "Noise", StemNoiseColor),
    CROWD("crowd", "Crowd", StemCrowdColor),
    WIND("wind", "Wind / Lead", StemWindColor),
    RESIDUAL("residual", "Residual", StemResidualColor);

    companion object {
        fun fromKey(key: String): StemRole = entries.find { it.key == key } ?: OTHER
    }
}

data class SeparationModel(
    val id: String,
    val displayName: String,
    val shortName: String,
    val architecture: ModelArchitecture,
    val categoryTag: String,
    val description: String,
    val dspStrategy: String,
    val algorithm: DspAlgorithmKind,
    val stemRoles: List<StemRole>,
    val defaultFftSize: Int,
    val defaultOverlapPercent: Int,
    val defaultAggressiveness: Float,
    val lowCutHz: Float = 150f,
    val highCutHz: Float = 6500f,
    val qualityScore: Int, // 1..5
    val speedScore: Int,   // 1..5
    val estimatedRamMb: Int,
    val isCustom: Boolean = false,
    val sourceFileName: String? = null
)

/**
 * Full UVR5 / desktop WebUI model catalog (58 built-in profiles across MDX-Net,
 * BS-RoFormer / Mel-Band-RoFormer / MDX23C, VR Architecture, Demucs v1–v4,
 * and Ensemble modes) plus helpers for custom user-registered models.
 */
object UvrModelCatalog {

    val builtInModels: List<SeparationModel> = listOf(
        // ==================== MDX-Net (22 models) ====================
        SeparationModel(
            id = "mdx_net_inst_hq3",
            displayName = "UVR-MDX-NET-Inst_HQ_3",
            shortName = "Inst HQ 3",
            architecture = ModelArchitecture.MDX_NET,
            categoryTag = "2-Stem",
            description = "Balanced studio vocal removal with crisp stereo preservation and smooth instrumental recovery.",
            dspStrategy = "Mid/Side coherence soft-mask + formant band weighting",
            algorithm = DspAlgorithmKind.VOCAL_MS_BALANCED,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 2048, defaultOverlapPercent = 75, defaultAggressiveness = 0.72f,
            lowCutHz = 150f, highCutHz = 6500f, qualityScore = 5, speedScore = 4, estimatedRamMb = 95
        ),
        SeparationModel(
            id = "mdx_net_inst_hq1",
            displayName = "UVR-MDX-NET-Inst_HQ_1",
            shortName = "Inst HQ 1",
            architecture = ModelArchitecture.MDX_NET,
            categoryTag = "2-Stem",
            description = "First-gen high-quality instrumental extractor tuned for pop and rock mixes.",
            dspStrategy = "Wide vocal band M/S soft-masking",
            algorithm = DspAlgorithmKind.VOCAL_MS_BALANCED,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 2048, defaultOverlapPercent = 75, defaultAggressiveness = 0.68f,
            lowCutHz = 140f, highCutHz = 6800f, qualityScore = 4, speedScore = 4, estimatedRamMb = 90
        ),
        SeparationModel(
            id = "mdx_net_inst_hq2",
            displayName = "UVR-MDX-NET-Inst_HQ_2",
            shortName = "Inst HQ 2",
            architecture = ModelArchitecture.MDX_NET,
            categoryTag = "2-Stem",
            description = "Refined instrumental recovery with tighter upper-mid vocal suppression.",
            dspStrategy = "Mid/Side coherence + tighter upper-mid taper",
            algorithm = DspAlgorithmKind.VOCAL_MS_BALANCED,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 2048, defaultOverlapPercent = 75, defaultAggressiveness = 0.74f,
            lowCutHz = 160f, highCutHz = 6200f, qualityScore = 4, speedScore = 4, estimatedRamMb = 95
        ),
        SeparationModel(
            id = "mdx_net_inst_hq4",
            displayName = "UVR-MDX-NET-Inst_HQ_4",
            shortName = "Inst HQ 4",
            architecture = ModelArchitecture.MDX_NET,
            categoryTag = "2-Stem",
            description = "High-precision instrumental extraction reducing vocal reverb bleed on dense tracks.",
            dspStrategy = "4096-pt M/S coherence + smooth formant roll-off",
            algorithm = DspAlgorithmKind.VOCAL_MS_SHARP,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 4096, defaultOverlapPercent = 75, defaultAggressiveness = 0.78f,
            lowCutHz = 165f, highCutHz = 5900f, qualityScore = 5, speedScore = 3, estimatedRamMb = 125
        ),
        SeparationModel(
            id = "mdx_net_inst_hq5",
            displayName = "UVR-MDX-NET-Inst_HQ_5",
            shortName = "Inst HQ 5",
            architecture = ModelArchitecture.MDX_NET,
            categoryTag = "2-Stem",
            description = "Latest MDX-Net HQ instrumental profile preserving wide cymbals and synth tails.",
            dspStrategy = "4096-pt harmonic-aware M/S extraction + stereo side boost",
            algorithm = DspAlgorithmKind.VOCAL_MS_SHARP,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 4096, defaultOverlapPercent = 75, defaultAggressiveness = 0.80f,
            lowCutHz = 175f, highCutHz = 5600f, qualityScore = 5, speedScore = 3, estimatedRamMb = 135
        ),
        SeparationModel(
            id = "mdx_net_inst_main",
            displayName = "UVR-MDX-NET-Inst_Main",
            shortName = "Inst Main",
            architecture = ModelArchitecture.MDX_NET,
            categoryTag = "2-Stem",
            description = "Flagship general-purpose MDX-Net instrumental separator with fast throughput.",
            dspStrategy = "Balanced M/S phase cancellation",
            algorithm = DspAlgorithmKind.VOCAL_MS_BALANCED,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 2048, defaultOverlapPercent = 50, defaultAggressiveness = 0.70f,
            lowCutHz = 155f, highCutHz = 6400f, qualityScore = 4, speedScore = 5, estimatedRamMb = 80
        ),
        SeparationModel(
            id = "mdx_net_inst_full_292",
            displayName = "UVR-MDX-NET-Inst_Full_292",
            shortName = "Inst Full 292",
            architecture = ModelArchitecture.MDX_NET,
            categoryTag = "2-Stem",
            description = "Extended full-spectrum instrumental profile keeping high air frequencies intact.",
            dspStrategy = "Full-band M/S mask with extended 8.5 kHz ceiling",
            algorithm = DspAlgorithmKind.VOCAL_MS_BALANCED,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 2048, defaultOverlapPercent = 75, defaultAggressiveness = 0.73f,
            lowCutHz = 130f, highCutHz = 8200f, qualityScore = 4, speedScore = 4, estimatedRamMb = 100
        ),
        SeparationModel(
            id = "mdx_net_voc_ft",
            displayName = "UVR-MDX-NET-Voc_FT",
            shortName = "Voc FT",
            architecture = ModelArchitecture.MDX_NET,
            categoryTag = "2-Stem",
            description = "Fine-tuned vocal extractor prioritizing clean, full-bodied acapella lead stems.",
            dspStrategy = "Sharp center formant mask + harmonic continuity",
            algorithm = DspAlgorithmKind.VOCAL_MS_SHARP,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 4096, defaultOverlapPercent = 75, defaultAggressiveness = 0.82f,
            lowCutHz = 180f, highCutHz = 5400f, qualityScore = 5, speedScore = 3, estimatedRamMb = 120
        ),
        SeparationModel(
            id = "mdx_net_main",
            displayName = "UVR_MDXNET_Main",
            shortName = "MDX Main",
            architecture = ModelArchitecture.MDX_NET,
            categoryTag = "2-Stem",
            description = "Classic UVR5 default vocal/instrumental model for balanced everyday tracks.",
            dspStrategy = "Mid/Side coherence soft-mask",
            algorithm = DspAlgorithmKind.VOCAL_MS_BALANCED,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 2048, defaultOverlapPercent = 75, defaultAggressiveness = 0.69f,
            lowCutHz = 150f, highCutHz = 6500f, qualityScore = 4, speedScore = 4, estimatedRamMb = 88
        ),
        SeparationModel(
            id = "mdx_net_9482",
            displayName = "UVR_MDXNET_9482",
            shortName = "MDX 9482",
            architecture = ModelArchitecture.MDX_NET,
            categoryTag = "2-Stem",
            description = "Smooth vocal isolation favoring natural breath and subtle reverb decay.",
            dspStrategy = "Gentle M/S extraction with wide upper band",
            algorithm = DspAlgorithmKind.VOCAL_MS_BALANCED,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 2048, defaultOverlapPercent = 75, defaultAggressiveness = 0.64f,
            lowCutHz = 135f, highCutHz = 7200f, qualityScore = 4, speedScore = 4, estimatedRamMb = 85
        ),
        SeparationModel(
            id = "mdx_net_kara",
            displayName = "UVR_MDXNET_KARA",
            shortName = "MDX Kara",
            architecture = ModelArchitecture.MDX_NET,
            categoryTag = "2-Stem",
            description = "Removes lead center vocals while keeping stereo backing harmonies and ad-libs.",
            dspStrategy = "Narrow center notch + stereo side preservation",
            algorithm = DspAlgorithmKind.KARAOKE_CUT,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 2048, defaultOverlapPercent = 50, defaultAggressiveness = 0.85f,
            lowCutHz = 170f, highCutHz = 6000f, qualityScore = 4, speedScore = 5, estimatedRamMb = 75
        ),
        SeparationModel(
            id = "mdx_net_kara_2",
            displayName = "UVR_MDXNET_KARA_2",
            shortName = "MDX Kara 2",
            architecture = ModelArchitecture.MDX_NET,
            categoryTag = "2-Stem",
            description = "Updated karaoke model with cleaner stereo backing vocal separation.",
            dspStrategy = "High-selectivity center suppression + side lift",
            algorithm = DspAlgorithmKind.KARAOKE_CUT,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 2048, defaultOverlapPercent = 75, defaultAggressiveness = 0.88f,
            lowCutHz = 185f, highCutHz = 5700f, qualityScore = 5, speedScore = 4, estimatedRamMb = 85
        ),
        SeparationModel(
            id = "mdx_net_1_9703",
            displayName = "UVR_MDXNET_1_9703",
            shortName = "MDX 1-9703",
            architecture = ModelArchitecture.MDX_NET,
            categoryTag = "2-Stem",
            description = "Alternative trained vocal separation profile strong on male/baritone leads.",
            dspStrategy = "Low-mid shifted vocal formant weighting",
            algorithm = DspAlgorithmKind.VOCAL_MS_BALANCED,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 2048, defaultOverlapPercent = 75, defaultAggressiveness = 0.72f,
            lowCutHz = 110f, highCutHz = 5800f, qualityScore = 4, speedScore = 4, estimatedRamMb = 88
        ),
        SeparationModel(
            id = "mdx_net_2_9682",
            displayName = "UVR_MDXNET_2_9682",
            shortName = "MDX 2-9682",
            architecture = ModelArchitecture.MDX_NET,
            categoryTag = "2-Stem",
            description = "Alternative vocal model tuned for bright pop and soprano lead registers.",
            dspStrategy = "Upper-mid shifted vocal formant weighting",
            algorithm = DspAlgorithmKind.VOCAL_MS_BALANCED,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 2048, defaultOverlapPercent = 75, defaultAggressiveness = 0.73f,
            lowCutHz = 210f, highCutHz = 7600f, qualityScore = 4, speedScore = 4, estimatedRamMb = 88
        ),
        SeparationModel(
            id = "mdx_net_3_9662",
            displayName = "UVR_MDXNET_3_9662",
            shortName = "MDX 3-9662",
            architecture = ModelArchitecture.MDX_NET,
            categoryTag = "2-Stem",
            description = "Conservative vocal separator with minimal phasing artifacts on acoustic tracks.",
            dspStrategy = "Soft coherence mask for low-artifact acoustic stems",
            algorithm = DspAlgorithmKind.VOCAL_MS_BALANCED,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 2048, defaultOverlapPercent = 75, defaultAggressiveness = 0.60f,
            lowCutHz = 150f, highCutHz = 6200f, qualityScore = 4, speedScore = 4, estimatedRamMb = 85
        ),
        SeparationModel(
            id = "kim_vocal_1",
            displayName = "Kim_Vocal_1",
            shortName = "Kim Vocal 1",
            architecture = ModelArchitecture.MDX_NET,
            categoryTag = "2-Stem",
            description = "Community favorite vocal extraction profile with low instrumental bleed.",
            dspStrategy = "Harmonic center masking + upper presence clarity",
            algorithm = DspAlgorithmKind.VOCAL_MS_SHARP,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 2048, defaultOverlapPercent = 75, defaultAggressiveness = 0.79f,
            lowCutHz = 170f, highCutHz = 6000f, qualityScore = 5, speedScore = 4, estimatedRamMb = 96
        ),
        SeparationModel(
            id = "kim_vocal_2",
            displayName = "Kim_Vocal_2",
            shortName = "Kim Vocal 2",
            architecture = ModelArchitecture.MDX_NET,
            categoryTag = "2-Stem",
            description = "Second-gen Kim vocal model prized for crisp acapellas and clean vocal tails.",
            dspStrategy = "4096-pt temporal-smoothed vocal isolation",
            algorithm = DspAlgorithmKind.VOCAL_MS_SHARP,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 4096, defaultOverlapPercent = 75, defaultAggressiveness = 0.83f,
            lowCutHz = 180f, highCutHz = 5700f, qualityScore = 5, speedScore = 3, estimatedRamMb = 128
        ),
        SeparationModel(
            id = "kim_inst",
            displayName = "Kim_Inst",
            shortName = "Kim Inst",
            architecture = ModelArchitecture.MDX_NET,
            categoryTag = "2-Stem",
            description = "Companion instrumental model tuned to leave drums, bass, and stereo width full.",
            dspStrategy = "Inverse vocal notch preserving bass & wide stereo",
            algorithm = DspAlgorithmKind.VOCAL_MS_BALANCED,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 2048, defaultOverlapPercent = 75, defaultAggressiveness = 0.76f,
            lowCutHz = 195f, highCutHz = 6200f, qualityScore = 5, speedScore = 4, estimatedRamMb = 96
        ),
        SeparationModel(
            id = "reverb_hq_foxjoy",
            displayName = "Reverb_HQ_By_FoxJoy",
            shortName = "FoxJoy Reverb",
            architecture = ModelArchitecture.MDX_NET,
            categoryTag = "De-Reverb",
            description = "Studio de-reverb profile separating tight dry vocals from ambient room reflections.",
            dspStrategy = "Spectral decay tail tracker + diffuse side filter",
            algorithm = DspAlgorithmKind.DEREVERB_DECAY,
            stemRoles = listOf(StemRole.DRY, StemRole.REVERB),
            defaultFftSize = 2048, defaultOverlapPercent = 75, defaultAggressiveness = 0.68f,
            lowCutHz = 120f, highCutHz = 9000f, qualityScore = 5, speedScore = 4, estimatedRamMb = 105
        ),
        SeparationModel(
            id = "mdx_crowd_hq_1",
            displayName = "UVR-MDX-NET_Crowd_HQ_1",
            shortName = "Crowd HQ 1",
            architecture = ModelArchitecture.MDX_NET,
            categoryTag = "Denoise",
            description = "Separates live audience cheering and diffuse crowd ambience from the main stage mix.",
            dspStrategy = "Diffuse broadband side-band suppression (300Hz–6kHz)",
            algorithm = DspAlgorithmKind.CROWD_DIFFUSE,
            stemRoles = listOf(StemRole.DRY, StemRole.CROWD),
            defaultFftSize = 2048, defaultOverlapPercent = 75, defaultAggressiveness = 0.72f,
            lowCutHz = 280f, highCutHz = 6000f, qualityScore = 4, speedScore = 4, estimatedRamMb = 100
        ),
        SeparationModel(
            id = "kuielab_a_drums",
            displayName = "kuielab_a_drums",
            shortName = "Kuielab Drums",
            architecture = ModelArchitecture.MDX_NET,
            categoryTag = "Single-Stem",
            description = "Isolates drum hits, kick punch, and percussion transients from the rest of the mix.",
            dspStrategy = "Spectral flux transient mask + hi-hat band weighting",
            algorithm = DspAlgorithmKind.SINGLE_DRUMS_FOCUS,
            stemRoles = listOf(StemRole.DRUMS, StemRole.RESIDUAL),
            defaultFftSize = 2048, defaultOverlapPercent = 75, defaultAggressiveness = 0.74f,
            lowCutHz = 40f, highCutHz = 12000f, qualityScore = 4, speedScore = 4, estimatedRamMb = 92
        ),
        SeparationModel(
            id = "kuielab_a_bass",
            displayName = "kuielab_a_bass",
            shortName = "Kuielab Bass",
            architecture = ModelArchitecture.MDX_NET,
            categoryTag = "Single-Stem",
            description = "Extracts sub-bass and bassline fundamentals cleanly into a dedicated stem.",
            dspStrategy = "Phase-coherent cosine low-pass crossover (< 240 Hz)",
            algorithm = DspAlgorithmKind.SINGLE_BASS_FOCUS,
            stemRoles = listOf(StemRole.BASS, StemRole.RESIDUAL),
            defaultFftSize = 4096, defaultOverlapPercent = 75, defaultAggressiveness = 0.75f,
            lowCutHz = 25f, highCutHz = 240f, qualityScore = 4, speedScore = 4, estimatedRamMb = 95
        ),
        SeparationModel(
            id = "kuielab_a_other",
            displayName = "kuielab_a_other",
            shortName = "Kuielab Other",
            architecture = ModelArchitecture.MDX_NET,
            categoryTag = "Single-Stem",
            description = "Focuses on non-vocal, non-percussive harmonic synths, pads, and instruments.",
            dspStrategy = "Wide harmonic residual isolation",
            algorithm = DspAlgorithmKind.SINGLE_OTHER_FOCUS,
            stemRoles = listOf(StemRole.OTHER, StemRole.RESIDUAL),
            defaultFftSize = 2048, defaultOverlapPercent = 75, defaultAggressiveness = 0.70f,
            lowCutHz = 180f, highCutHz = 8500f, qualityScore = 4, speedScore = 4, estimatedRamMb = 92
        ),
        SeparationModel(
            id = "kuielab_b_vocals",
            displayName = "kuielab_b_vocals",
            shortName = "Kuielab Vocals",
            architecture = ModelArchitecture.MDX_NET,
            categoryTag = "2-Stem",
            description = "Kuielab B-set vocal extractor balancing center focus with warm mid-range tone.",
            dspStrategy = "Mid/Side coherence soft-mask + warm formant range",
            algorithm = DspAlgorithmKind.VOCAL_MS_BALANCED,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 2048, defaultOverlapPercent = 75, defaultAggressiveness = 0.70f,
            lowCutHz = 160f, highCutHz = 6000f, qualityScore = 4, speedScore = 4, estimatedRamMb = 90
        ),

        // ==================== RoFormer / MDX23C (11 models) ====================
        SeparationModel(
            id = "bs_roformer_vocal_pro",
            displayName = "BS-RoFormer-Viperx-1297",
            shortName = "RoFormer 1297",
            architecture = ModelArchitecture.ROFORMER,
            categoryTag = "2-Stem",
            description = "Top-tier vocal separation benchmark with minimal backing bleed and ultra-crisp acapellas.",
            dspStrategy = "4096-pt narrow-center masking + harmonic smoothing",
            algorithm = DspAlgorithmKind.VOCAL_MS_SHARP,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 4096, defaultOverlapPercent = 75, defaultAggressiveness = 0.85f,
            lowCutHz = 185f, highCutHz = 5300f, qualityScore = 5, speedScore = 3, estimatedRamMb = 148
        ),
        SeparationModel(
            id = "bs_roformer_viperx_1296",
            displayName = "BS-RoFormer-Viperx-1296",
            shortName = "RoFormer 1296",
            architecture = ModelArchitecture.ROFORMER,
            categoryTag = "2-Stem",
            description = "Instrumental-tuned RoFormer variant excelling on dense electronic and metal tracks.",
            dspStrategy = "4096-pt sharp vocal cut + stereo side integrity",
            algorithm = DspAlgorithmKind.VOCAL_MS_SHARP,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 4096, defaultOverlapPercent = 75, defaultAggressiveness = 0.82f,
            lowCutHz = 175f, highCutHz = 5600f, qualityScore = 5, speedScore = 3, estimatedRamMb = 145
        ),
        SeparationModel(
            id = "bs_roformer_viperx_1053",
            displayName = "BS-RoFormer-Viperx-1053",
            shortName = "RoFormer 1053",
            architecture = ModelArchitecture.ROFORMER,
            categoryTag = "2-Stem",
            description = "Balanced RoFormer vocal profile preserving delicate falsetto and harmony nuances.",
            dspStrategy = "4096-pt wide-treble vocal harmonic masking",
            algorithm = DspAlgorithmKind.VOCAL_MS_BALANCED,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 4096, defaultOverlapPercent = 75, defaultAggressiveness = 0.77f,
            lowCutHz = 170f, highCutHz = 6900f, qualityScore = 5, speedScore = 3, estimatedRamMb = 142
        ),
        SeparationModel(
            id = "bs_roformer_resurrection",
            displayName = "BS-RoFormer-Resurrection",
            shortName = "RoFormer Res.",
            architecture = ModelArchitecture.ROFORMER,
            categoryTag = "2-Stem",
            description = "Refined dual-pass RoFormer preset targeting zero phasing on studio vocal stems.",
            dspStrategy = "Two-stage M/S Wiener fusion (4096-pt)",
            algorithm = DspAlgorithmKind.ENSEMBLE_FUSION,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 4096, defaultOverlapPercent = 75, defaultAggressiveness = 0.81f,
            lowCutHz = 175f, highCutHz = 5800f, qualityScore = 5, speedScore = 2, estimatedRamMb = 175
        ),
        SeparationModel(
            id = "mel_band_roformer_vocal_kim",
            displayName = "Mel-Band-RoFormer-Vocal-Kim",
            shortName = "Mel-Band Kim",
            architecture = ModelArchitecture.ROFORMER,
            categoryTag = "2-Stem",
            description = "Flagship Mel-Band vocal profile prized for studio-clean acapellas and airy highs.",
            dspStrategy = "4096-pt smoothed formant mask + airy high taper",
            algorithm = DspAlgorithmKind.VOCAL_MS_SHARP,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 4096, defaultOverlapPercent = 75, defaultAggressiveness = 0.86f,
            lowCutHz = 180f, highCutHz = 6200f, qualityScore = 5, speedScore = 3, estimatedRamMb = 152
        ),
        SeparationModel(
            id = "mel_band_roformer_karaoke",
            displayName = "Mel-Band-RoFormer-Karaoke",
            shortName = "Mel-Band Kara",
            architecture = ModelArchitecture.ROFORMER,
            categoryTag = "2-Stem",
            description = "Precision karaoke separation removing center lead vocals while keeping backing harmonies.",
            dspStrategy = "High-resolution center lead suppression",
            algorithm = DspAlgorithmKind.KARAOKE_CUT,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 4096, defaultOverlapPercent = 75, defaultAggressiveness = 0.90f,
            lowCutHz = 190f, highCutHz = 5600f, qualityScore = 5, speedScore = 3, estimatedRamMb = 148
        ),
        SeparationModel(
            id = "mel_band_roformer_dereverb",
            displayName = "Mel-Band-RoFormer-DeReverb",
            shortName = "Mel-Band DeRev",
            architecture = ModelArchitecture.ROFORMER,
            categoryTag = "De-Reverb",
            description = "High-resolution dereverberation pulling dry vocal clarity out of wet halls.",
            dspStrategy = "4096-pt spectral tail attenuation",
            algorithm = DspAlgorithmKind.DEREVERB_DECAY,
            stemRoles = listOf(StemRole.DRY, StemRole.REVERB),
            defaultFftSize = 4096, defaultOverlapPercent = 75, defaultAggressiveness = 0.72f,
            lowCutHz = 120f, highCutHz = 9500f, qualityScore = 5, speedScore = 3, estimatedRamMb = 150
        ),
        SeparationModel(
            id = "mel_band_roformer_crowd",
            displayName = "Mel-Band-RoFormer-Crowd",
            shortName = "Mel-Band Crowd",
            architecture = ModelArchitecture.ROFORMER,
            categoryTag = "Denoise",
            description = "Clean live concert crowd separation keeping guitars and vocals crisp.",
            dspStrategy = "4096-pt diffuse ambience & audience suppression",
            algorithm = DspAlgorithmKind.CROWD_DIFFUSE,
            stemRoles = listOf(StemRole.DRY, StemRole.CROWD),
            defaultFftSize = 4096, defaultOverlapPercent = 75, defaultAggressiveness = 0.76f,
            lowCutHz = 260f, highCutHz = 6500f, qualityScore = 5, speedScore = 3, estimatedRamMb = 150
        ),
        SeparationModel(
            id = "mdx23c_8kfft_instvoc_hq",
            displayName = "MDX23C-8KFFT-InstVoc_HQ",
            shortName = "MDX23C HQ",
            architecture = ModelArchitecture.ROFORMER,
            categoryTag = "2-Stem",
            description = "High-FFT vocal/instrumental model designed for crisp transient and bass detail.",
            dspStrategy = "High-resolution dual-pass M/S Wiener mask",
            algorithm = DspAlgorithmKind.ENSEMBLE_FUSION,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 4096, defaultOverlapPercent = 75, defaultAggressiveness = 0.78f,
            lowCutHz = 155f, highCutHz = 6400f, qualityScore = 5, speedScore = 2, estimatedRamMb = 165
        ),
        SeparationModel(
            id = "mdx23c_8kfft_instvoc_hq2",
            displayName = "MDX23C-8KFFT-InstVoc_HQ_2",
            shortName = "MDX23C HQ 2",
            architecture = ModelArchitecture.ROFORMER,
            categoryTag = "2-Stem",
            description = "Updated MDX23C HQ 2 balancing ultra-low instrumental bleed with natural vocal warmth.",
            dspStrategy = "Refined dual-pass harmonic + Wiener fusion",
            algorithm = DspAlgorithmKind.ENSEMBLE_FUSION,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 4096, defaultOverlapPercent = 75, defaultAggressiveness = 0.80f,
            lowCutHz = 165f, highCutHz = 6100f, qualityScore = 5, speedScore = 2, estimatedRamMb = 172
        ),
        SeparationModel(
            id = "mdx23c_dereverb_aufr33",
            displayName = "MDX23C-De-Reverb-aufr33",
            shortName = "MDX23C DeRev",
            architecture = ModelArchitecture.ROFORMER,
            categoryTag = "De-Reverb",
            description = "Popular community dereverb preset restoring intimacy to heavily reverbed vocals.",
            dspStrategy = "Aggressive temporal decay + side-energy split",
            algorithm = DspAlgorithmKind.DEREVERB_DECAY,
            stemRoles = listOf(StemRole.DRY, StemRole.REVERB),
            defaultFftSize = 4096, defaultOverlapPercent = 75, defaultAggressiveness = 0.78f,
            lowCutHz = 130f, highCutHz = 8800f, qualityScore = 5, speedScore = 3, estimatedRamMb = 155
        ),

        // ==================== Demucs v1–v4 (9 models) ====================
        SeparationModel(
            id = "htdemucs_v4_4stem",
            displayName = "htdemucs (Demucs v4 4-Stem)",
            shortName = "htdemucs",
            architecture = ModelArchitecture.DEMUCS,
            categoryTag = "4-Stem",
            description = "Standard hybrid transformer Demucs splitting Vocals, Drums, Bass, and Other.",
            dspStrategy = "Sub-bass crossover + transient flux drum mask + M/S vocals",
            algorithm = DspAlgorithmKind.FOUR_STEM_SPLIT,
            stemRoles = listOf(StemRole.VOCALS, StemRole.DRUMS, StemRole.BASS, StemRole.OTHER),
            defaultFftSize = 2048, defaultOverlapPercent = 75, defaultAggressiveness = 0.68f,
            lowCutHz = 220f, highCutHz = 4800f, qualityScore = 4, speedScore = 3, estimatedRamMb = 185
        ),
        SeparationModel(
            id = "htdemucs_ft",
            displayName = "htdemucs_ft (Fine-Tuned 4-Stem)",
            shortName = "htdemucs_ft",
            architecture = ModelArchitecture.DEMUCS,
            categoryTag = "4-Stem",
            description = "Fine-tuned 4-stem Demucs v4 with sharper transient drum & bass isolation.",
            dspStrategy = "4096-pt hybrid crossover + sharp transient weighting",
            algorithm = DspAlgorithmKind.FOUR_STEM_SPLIT,
            stemRoles = listOf(StemRole.VOCALS, StemRole.DRUMS, StemRole.BASS, StemRole.OTHER),
            defaultFftSize = 4096, defaultOverlapPercent = 75, defaultAggressiveness = 0.76f,
            lowCutHz = 200f, highCutHz = 5200f, qualityScore = 5, speedScore = 2, estimatedRamMb = 215
        ),
        SeparationModel(
            id = "htdemucs_6s",
            displayName = "htdemucs_6s (6-Stem Studio)",
            shortName = "htdemucs 6s",
            architecture = ModelArchitecture.DEMUCS,
            categoryTag = "6-Stem",
            description = "Six-stem decomposition separating Vocals, Drums, Bass, Guitar, Piano, and Other.",
            dspStrategy = "Multi-band harmonic split + transient drums + sub-bass crossover",
            algorithm = DspAlgorithmKind.SIX_STEM_SPLIT,
            stemRoles = listOf(
                StemRole.VOCALS, StemRole.DRUMS, StemRole.BASS,
                StemRole.GUITAR, StemRole.PIANO, StemRole.OTHER
            ),
            defaultFftSize = 4096, defaultOverlapPercent = 75, defaultAggressiveness = 0.72f,
            lowCutHz = 210f, highCutHz = 5000f, qualityScore = 5, speedScore = 2, estimatedRamMb = 260
        ),
        SeparationModel(
            id = "hdemucs_mmi",
            displayName = "hdemucs_mmi (Hybrid v3)",
            shortName = "hdemucs_mmi",
            architecture = ModelArchitecture.DEMUCS,
            categoryTag = "4-Stem",
            description = "Smooth Hybrid Demucs v3 profile with warm musical bass and natural drum tails.",
            dspStrategy = "Balanced 4-band harmonic/percussive split",
            algorithm = DspAlgorithmKind.FOUR_STEM_SPLIT,
            stemRoles = listOf(StemRole.VOCALS, StemRole.DRUMS, StemRole.BASS, StemRole.OTHER),
            defaultFftSize = 2048, defaultOverlapPercent = 75, defaultAggressiveness = 0.65f,
            lowCutHz = 225f, highCutHz = 4900f, qualityScore = 4, speedScore = 3, estimatedRamMb = 175
        ),
        SeparationModel(
            id = "demucs_mdx",
            displayName = "mdx (Demucs v3 MDX)",
            shortName = "Demucs mdx",
            architecture = ModelArchitecture.DEMUCS,
            categoryTag = "4-Stem",
            description = "MDX-winning Demucs v3 model tuned for pop and electronic four-stem splits.",
            dspStrategy = "Tight vocal/drum crossover split",
            algorithm = DspAlgorithmKind.FOUR_STEM_SPLIT,
            stemRoles = listOf(StemRole.VOCALS, StemRole.DRUMS, StemRole.BASS, StemRole.OTHER),
            defaultFftSize = 2048, defaultOverlapPercent = 50, defaultAggressiveness = 0.70f,
            lowCutHz = 215f, highCutHz = 5000f, qualityScore = 4, speedScore = 4, estimatedRamMb = 160
        ),
        SeparationModel(
            id = "demucs_mdx_extra",
            displayName = "mdx_extra (Demucs v3 Extra)",
            shortName = "mdx_extra",
            architecture = ModelArchitecture.DEMUCS,
            categoryTag = "4-Stem",
            description = "Extra-data Demucs v3 offering cleaner separation on acoustic and live ensembles.",
            dspStrategy = "4096-pt 4-stem harmonic residual split",
            algorithm = DspAlgorithmKind.FOUR_STEM_SPLIT,
            stemRoles = listOf(StemRole.VOCALS, StemRole.DRUMS, StemRole.BASS, StemRole.OTHER),
            defaultFftSize = 4096, defaultOverlapPercent = 75, defaultAggressiveness = 0.71f,
            lowCutHz = 205f, highCutHz = 4700f, qualityScore = 4, speedScore = 3, estimatedRamMb = 190
        ),
        SeparationModel(
            id = "demucs_mdx_q",
            displayName = "mdx_q (Quantized Fast)",
            shortName = "mdx_q",
            architecture = ModelArchitecture.DEMUCS,
            categoryTag = "4-Stem",
            description = "Lightweight quantized 4-stem profile for quick mobile sketches.",
            dspStrategy = "Fast 1024-pt 4-stem split",
            algorithm = DspAlgorithmKind.FOUR_STEM_SPLIT,
            stemRoles = listOf(StemRole.VOCALS, StemRole.DRUMS, StemRole.BASS, StemRole.OTHER),
            defaultFftSize = 1024, defaultOverlapPercent = 50, defaultAggressiveness = 0.66f,
            lowCutHz = 220f, highCutHz = 4600f, qualityScore = 3, speedScore = 5, estimatedRamMb = 115
        ),
        SeparationModel(
            id = "demucs_mdx_extra_q",
            displayName = "mdx_extra_q (Quantized Extra)",
            shortName = "mdx_extra_q",
            architecture = ModelArchitecture.DEMUCS,
            categoryTag = "4-Stem",
            description = "Compact fast variant of mdx_extra balancing low RAM use and solid stem separation.",
            dspStrategy = "Fast 2048-pt 50% overlap 4-stem split",
            algorithm = DspAlgorithmKind.FOUR_STEM_SPLIT,
            stemRoles = listOf(StemRole.VOCALS, StemRole.DRUMS, StemRole.BASS, StemRole.OTHER),
            defaultFftSize = 2048, defaultOverlapPercent = 50, defaultAggressiveness = 0.69f,
            lowCutHz = 210f, highCutHz = 4800f, qualityScore = 4, speedScore = 4, estimatedRamMb = 128
        ),
        SeparationModel(
            id = "demucs_legacy",
            displayName = "demucs (Classic v2)",
            shortName = "Demucs v2",
            architecture = ModelArchitecture.DEMUCS,
            categoryTag = "4-Stem",
            description = "Legacy Demucs v2 4-stem profile retained for full desktop WebUI parity.",
            dspStrategy = "Classic 4-stem frequency/transient mask",
            algorithm = DspAlgorithmKind.FOUR_STEM_SPLIT,
            stemRoles = listOf(StemRole.VOCALS, StemRole.DRUMS, StemRole.BASS, StemRole.OTHER),
            defaultFftSize = 2048, defaultOverlapPercent = 50, defaultAggressiveness = 0.62f,
            lowCutHz = 230f, highCutHz = 4600f, qualityScore = 3, speedScore = 4, estimatedRamMb = 135
        ),

        // ==================== VR Architecture (13 key models) ====================
        SeparationModel(
            id = "vr_1_hp_uvr",
            displayName = "1_HP-UVR",
            shortName = "1_HP-UVR",
            architecture = ModelArchitecture.VR_ARCH,
            categoryTag = "2-Stem",
            description = "Classic high-pass VR vocal/instrumental model for clean midrange mixes.",
            dspStrategy = "Mid/Side high-pass vocal mask",
            algorithm = DspAlgorithmKind.VOCAL_MS_BALANCED,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 2048, defaultOverlapPercent = 50, defaultAggressiveness = 0.72f,
            lowCutHz = 180f, highCutHz = 6200f, qualityScore = 4, speedScore = 5, estimatedRamMb = 72
        ),
        SeparationModel(
            id = "vr_2_hp_uvr",
            displayName = "2_HP-UVR",
            shortName = "2_HP-UVR",
            architecture = ModelArchitecture.VR_ARCH,
            categoryTag = "2-Stem",
            description = "Alternative VR high-pass model reducing hi-hat spill in isolated vocals.",
            dspStrategy = "Band-limited M/S vocal extraction",
            algorithm = DspAlgorithmKind.VOCAL_MS_BALANCED,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 2048, defaultOverlapPercent = 75, defaultAggressiveness = 0.75f,
            lowCutHz = 190f, highCutHz = 5400f, qualityScore = 4, speedScore = 4, estimatedRamMb = 78
        ),
        SeparationModel(
            id = "vr_3_hp_vocal_uvr",
            displayName = "3_HP-Vocal-UVR",
            shortName = "3_HP-Vocal",
            architecture = ModelArchitecture.VR_ARCH,
            categoryTag = "2-Stem",
            description = "Vocal-priority VR architecture producing focused acapella stems.",
            dspStrategy = "Sharp center vocal focus + low rumble cut",
            algorithm = DspAlgorithmKind.VOCAL_MS_SHARP,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 2048, defaultOverlapPercent = 75, defaultAggressiveness = 0.80f,
            lowCutHz = 200f, highCutHz = 5800f, qualityScore = 4, speedScore = 4, estimatedRamMb = 82
        ),
        SeparationModel(
            id = "vr_4_hp_vocal_uvr",
            displayName = "4_HP-Vocal-UVR",
            shortName = "4_HP-Vocal",
            architecture = ModelArchitecture.VR_ARCH,
            categoryTag = "2-Stem",
            description = "Second-gen VR vocal model with gentler high-frequency vocal preservation.",
            dspStrategy = "Airy center vocal mask",
            algorithm = DspAlgorithmKind.VOCAL_MS_SHARP,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 2048, defaultOverlapPercent = 75, defaultAggressiveness = 0.76f,
            lowCutHz = 175f, highCutHz = 6900f, qualityScore = 4, speedScore = 4, estimatedRamMb = 82
        ),
        SeparationModel(
            id = "vr_5_hp_karaoke_uvr",
            displayName = "5_HP-Karaoke-UVR",
            shortName = "5_HP-Karaoke",
            architecture = ModelArchitecture.VR_ARCH,
            categoryTag = "2-Stem",
            description = "Classic VR karaoke separator keeping wide backing harmonies audible.",
            dspStrategy = "Wide-band center lead suppression",
            algorithm = DspAlgorithmKind.KARAOKE_CUT,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 1024, defaultOverlapPercent = 50, defaultAggressiveness = 0.86f,
            lowCutHz = 170f, highCutHz = 6000f, qualityScore = 4, speedScore = 5, estimatedRamMb = 68
        ),
        SeparationModel(
            id = "vr_6_hp_karaoke_uvr",
            displayName = "6_HP-Karaoke-UVR",
            shortName = "6_HP-Karaoke",
            architecture = ModelArchitecture.VR_ARCH,
            categoryTag = "2-Stem",
            description = "Stronger VR karaoke variant for tracks with loud centered lead vocals.",
            dspStrategy = "High-depth stereo center notch",
            algorithm = DspAlgorithmKind.KARAOKE_CUT,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 2048, defaultOverlapPercent = 50, defaultAggressiveness = 0.90f,
            lowCutHz = 165f, highCutHz = 6400f, qualityScore = 4, speedScore = 5, estimatedRamMb = 70
        ),
        SeparationModel(
            id = "karaoke_hp2",
            displayName = "9_HP2-UVR Fast",
            shortName = "9_HP2-UVR",
            architecture = ModelArchitecture.VR_ARCH,
            categoryTag = "2-Stem",
            description = "Aggressive stereo-center lead suppression tuned for fast backing renders.",
            dspStrategy = "Wide-band center notch + stereo width boost",
            algorithm = DspAlgorithmKind.KARAOKE_CUT,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 1024, defaultOverlapPercent = 50, defaultAggressiveness = 0.92f,
            lowCutHz = 140f, highCutHz = 7500f, qualityScore = 3, speedScore = 5, estimatedRamMb = 65
        ),
        SeparationModel(
            id = "vr_17_hp_wind_inst",
            displayName = "17_HP-Wind_Inst-UVR",
            shortName = "Wind Inst",
            architecture = ModelArchitecture.VR_ARCH,
            categoryTag = "Single-Stem",
            description = "Isolates woodwind, brass, and solo melodic lead lines from backing tracks.",
            dspStrategy = "Narrow harmonic lead formant extraction (380Hz–4.2kHz)",
            algorithm = DspAlgorithmKind.WIND_LEAD_BAND,
            stemRoles = listOf(StemRole.WIND, StemRole.RESIDUAL),
            defaultFftSize = 2048, defaultOverlapPercent = 75, defaultAggressiveness = 0.74f,
            lowCutHz = 380f, highCutHz = 4200f, qualityScore = 4, speedScore = 4, estimatedRamMb = 78
        ),
        SeparationModel(
            id = "vr_dereverb",
            displayName = "UVR-DeEcho-DeReverb",
            shortName = "VR De-Reverb",
            architecture = ModelArchitecture.VR_ARCH,
            categoryTag = "De-Reverb",
            description = "Attenuates diffuse room tails and slapback echoes into Dry and Reverb stems.",
            dspStrategy = "Temporal decay tracking + diffuse side-energy suppression",
            algorithm = DspAlgorithmKind.DEREVERB_DECAY,
            stemRoles = listOf(StemRole.DRY, StemRole.REVERB),
            defaultFftSize = 2048, defaultOverlapPercent = 75, defaultAggressiveness = 0.62f,
            lowCutHz = 120f, highCutHz = 9000f, qualityScore = 4, speedScore = 4, estimatedRamMb = 110
        ),
        SeparationModel(
            id = "vr_de_echo_normal",
            displayName = "UVR-De-Echo-Normal",
            shortName = "De-Echo Norm",
            architecture = ModelArchitecture.VR_ARCH,
            categoryTag = "De-Reverb",
            description = "Gentle slapback echo cleanup preserving natural vocal room tone.",
            dspStrategy = "Soft temporal decay tail gating",
            algorithm = DspAlgorithmKind.DEREVERB_DECAY,
            stemRoles = listOf(StemRole.DRY, StemRole.REVERB),
            defaultFftSize = 2048, defaultOverlapPercent = 75, defaultAggressiveness = 0.50f,
            lowCutHz = 110f, highCutHz = 9500f, qualityScore = 4, speedScore = 4, estimatedRamMb = 92
        ),
        SeparationModel(
            id = "vr_de_echo_aggressive",
            displayName = "UVR-De-Echo-Aggressive",
            shortName = "De-Echo Aggr",
            architecture = ModelArchitecture.VR_ARCH,
            categoryTag = "De-Reverb",
            description = "Heavy delay and long-tail echo stripping for podcast and live vocal tracks.",
            dspStrategy = "Deep temporal decay + aggressive diffuse gating",
            algorithm = DspAlgorithmKind.DEREVERB_DECAY,
            stemRoles = listOf(StemRole.DRY, StemRole.REVERB),
            defaultFftSize = 2048, defaultOverlapPercent = 75, defaultAggressiveness = 0.88f,
            lowCutHz = 140f, highCutHz = 8200f, qualityScore = 4, speedScore = 4, estimatedRamMb = 104
        ),
        SeparationModel(
            id = "vr_denoise",
            displayName = "UVR-DeNoise",
            shortName = "UVR DeNoise",
            architecture = ModelArchitecture.VR_ARCH,
            categoryTag = "Denoise",
            description = "Removes hiss, static hum, and broadband background noise into a separate Noise stem.",
            dspStrategy = "Adaptive spectral noise-floor estimation & subtraction",
            algorithm = DspAlgorithmKind.DENOISE_FLOOR,
            stemRoles = listOf(StemRole.DRY, StemRole.NOISE),
            defaultFftSize = 2048, defaultOverlapPercent = 75, defaultAggressiveness = 0.72f,
            lowCutHz = 80f, highCutHz = 12000f, qualityScore = 4, speedScore = 4, estimatedRamMb = 86
        ),
        SeparationModel(
            id = "vr_denoise_lite",
            displayName = "UVR-DeNoise-Lite",
            shortName = "DeNoise Lite",
            architecture = ModelArchitecture.VR_ARCH,
            categoryTag = "Denoise",
            description = "Subtle hiss cleanup maintaining full high-frequency air and subtle ambience.",
            dspStrategy = "Gentle spectral floor attenuation",
            algorithm = DspAlgorithmKind.DENOISE_FLOOR,
            stemRoles = listOf(StemRole.DRY, StemRole.NOISE),
            defaultFftSize = 2048, defaultOverlapPercent = 75, defaultAggressiveness = 0.45f,
            lowCutHz = 80f, highCutHz = 14000f, qualityScore = 4, speedScore = 5, estimatedRamMb = 76
        ),

        // ==================== Ensemble Modes (3 models) ====================
        SeparationModel(
            id = "ensemble_mdx_vr",
            displayName = "Ensemble (MDX + VR)",
            shortName = "Ensemble Pro",
            architecture = ModelArchitecture.ENSEMBLE,
            categoryTag = "2-Stem",
            description = "Dual-pass spectral blend combining M/S Wiener filtering and formant coherence masking.",
            dspStrategy = "Two-stage spectral fusion with residual phase cleanup",
            algorithm = DspAlgorithmKind.ENSEMBLE_FUSION,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 4096, defaultOverlapPercent = 75, defaultAggressiveness = 0.78f,
            lowCutHz = 150f, highCutHz = 6800f, qualityScore = 5, speedScore = 2, estimatedRamMb = 210
        ),
        SeparationModel(
            id = "ensemble_roformer_demucs",
            displayName = "Ensemble (RoFormer + Demucs)",
            shortName = "RoF + Demucs",
            architecture = ModelArchitecture.ENSEMBLE,
            categoryTag = "2-Stem",
            description = "Maximum-precision vocal extraction blending sharp center masks with Wiener residual.",
            dspStrategy = "Tight 4096-pt Wiener + harmonic formant ensemble",
            algorithm = DspAlgorithmKind.ENSEMBLE_FUSION,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 4096, defaultOverlapPercent = 75, defaultAggressiveness = 0.85f,
            lowCutHz = 180f, highCutHz = 5600f, qualityScore = 5, speedScore = 2, estimatedRamMb = 240
        ),
        SeparationModel(
            id = "ensemble_vocal_hq",
            displayName = "Ensemble (Vocal Clean HQ)",
            shortName = "Vocal Clean HQ",
            architecture = ModelArchitecture.ENSEMBLE,
            categoryTag = "2-Stem",
            description = "Stacked harmonic extraction targeting crystal-clear vocals for remixing and sampling.",
            dspStrategy = "Dual-stage harmonic + center-coherence fusion",
            algorithm = DspAlgorithmKind.ENSEMBLE_FUSION,
            stemRoles = listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL),
            defaultFftSize = 4096, defaultOverlapPercent = 75, defaultAggressiveness = 0.88f,
            lowCutHz = 185f, highCutHz = 5400f, qualityScore = 5, speedScore = 2, estimatedRamMb = 225
        )
    )

    val DEFAULT: SeparationModel = builtInModels.first()

    val ALL_FILTER_CATEGORIES = listOf("All", "2-Stem", "4-Stem", "6-Stem", "De-Reverb", "Denoise", "Single-Stem")

    fun findById(id: String, customModels: List<SeparationModel> = emptyList()): SeparationModel =
        customModels.find { it.id == id }
            ?: builtInModels.find { it.id == id }
            ?: DEFAULT
}

enum class OutputFormat(val id: String, val label: String, val bitDepth: Int, val extension: String) {
    WAV_16("wav_16", "WAV 16-bit PCM", 16, "wav"),
    WAV_24("wav_24", "WAV 24-bit PCM", 24, "wav");

    companion object {
        fun fromId(id: String): OutputFormat = entries.find { it.id == id } ?: WAV_16
    }
}

data class SeparationParams(
    val model: SeparationModel = UvrModelCatalog.DEFAULT,
    val fftSize: Int = model.defaultFftSize,
    val overlapPercent: Int = model.defaultOverlapPercent,
    val aggressiveness: Float = model.defaultAggressiveness,
    val postFilterEnabled: Boolean = true,
    val invertPrimaryStem: Boolean = false,
    val normalizePeak: Boolean = true,
    val outputFormat: OutputFormat = OutputFormat.WAV_16
)

data class AudioMetadata(
    val uriString: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val sampleRate: Int,
    val channels: Int,
    val previewWaveform: List<Float> = emptyList(),
    val isSynthesizedTestMix: Boolean = false
)

enum class PipelineStage(val order: Int, val title: String, val detail: String) {
    DECODE(0, "Decode Audio", "Extracting stereo PCM frames"),
    STFT(1, "STFT Analysis", "Computing windowed FFT spectrogram"),
    MASK(2, "Model Masking", "Applying spectral separation profile"),
    ISTFT(3, "ISTFT Synthesis", "Overlap-add waveform reconstruction"),
    EXPORT(4, "Stem Export", "Normalizing & writing WAV stems")
}

enum class StageStatus {
    PENDING, ACTIVE, DONE, FAILED
}

data class LogEntry(
    val timestampLabel: String,
    val message: String,
    val isHighlight: Boolean = false
)

enum class JobState {
    IDLE, RUNNING, COMPLETED, CANCELLED, FAILED
}

data class ProcessingProgress(
    val state: JobState = JobState.IDLE,
    val activeTrackName: String = "",
    val activeModel: SeparationModel = UvrModelCatalog.DEFAULT,
    val overallProgress: Float = 0f,
    val stageStatuses: Map<PipelineStage, StageStatus> = PipelineStage.entries.associateWith { StageStatus.PENDING },
    val currentStageLabel: String = "Ready to process",
    val elapsedMs: Long = 0L,
    val estimatedRemainingMs: Long = 0L,
    val sampleRate: Int = 44100,
    val frameCount: Int = 0,
    val fftSize: Int = 2048,
    val liveSpectrum: List<Float> = List(32) { 0f },
    val consoleLog: List<LogEntry> = emptyList(),
    val completedJobId: Long? = null,
    val errorMessage: String? = null
)

data class QueuedFile(
    val id: String,
    val metadata: AudioMetadata,
    val model: SeparationModel
)

data class StemOutputResult(
    val role: StemRole,
    val filePath: String,
    val sizeBytes: Long,
    val peakDb: Float,
    val rmsDb: Float,
    val waveformPeaks: List<Float>
)

fun formatDuration(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%d:%02d".format(minutes, seconds)
}

fun formatDurationWithTenths(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val minutes = (safe / 60_000L)
    val seconds = (safe % 60_000L) / 1000L
    val tenths = (safe % 1000L) / 100L
    return "%02d:%02d.%d".format(minutes, seconds, tenths)
}

fun formatFileSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return "%.1f KB".format(kb)
    val mb = kb / 1024.0
    return "%.1f MB".format(mb)
}

fun linearGainToDbString(gain: Float): String {
    if (gain <= 0.001f) return "-inf dB"
    val db = 20.0 * kotlin.math.log10(gain.toDouble())
    return if (db >= 0.0) "+%.1f dB".format(db) else "%.1f dB".format(db)
}
