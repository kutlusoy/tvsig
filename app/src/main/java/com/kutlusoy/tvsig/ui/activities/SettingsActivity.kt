package com.kutlusoy.tvsig.ui.activities

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.kutlusoy.tvsig.BuildConfig
import com.kutlusoy.tvsig.R
import com.kutlusoy.tvsig.databinding.ActivitySettingsBinding
import com.kutlusoy.tvsig.models.AppLanguage
import com.kutlusoy.tvsig.models.Constants
import com.kutlusoy.tvsig.models.SourceType
import com.kutlusoy.tvsig.ui.dialogs.ChangePinDialog
import com.kutlusoy.tvsig.ui.dialogs.FolderPickerDialog
import com.kutlusoy.tvsig.ui.dialogs.RemoteSetupDialog
import com.kutlusoy.tvsig.utils.LanguageHelper
import com.kutlusoy.tvsig.utils.OrientationHelper
import com.kutlusoy.tvsig.utils.UpdateErrorText
import com.kutlusoy.tvsig.utils.PreferenceHelper
import com.kutlusoy.tvsig.viewmodels.SettingsViewModel
import com.kutlusoy.tvsig.viewmodels.UpdateViewModel
import kotlinx.coroutines.launch
import kotlin.math.abs

class SettingsActivity : AppCompatActivity() {
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(com.kutlusoy.tvsig.utils.DisplayScale.wrap(newBase))
    }


    private lateinit var binding: ActivitySettingsBinding
    private val viewModel: SettingsViewModel by viewModels()
    private val updateViewModel: UpdateViewModel by viewModels()
    private var bindingFields = false
    private var rotation = 0

    private val delayOptions = listOf(3, 5, 8, 10, 15, 20, 30, 45, 60, 90, 120, 180, 300)
    private val carouselMinutes = listOf(0, 1, 2, 3, 5, 10, 15, 30, 60)
    private val orientationOptions: List<Int> by lazy {
        val all = listOf(
            OrientationHelper.ORIENTATION_AUTO,
            OrientationHelper.ORIENTATION_LANDSCAPE,
            OrientationHelper.ORIENTATION_90,
            OrientationHelper.ORIENTATION_180,
            OrientationHelper.ORIENTATION_270
        )
        if (OrientationHelper.isTvDevice(this)) all.drop(1) else all
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val padding = OrientationHelper.rotateInsets(bars.left, bars.top, bars.right, bars.bottom, rotation)
            view.setPadding(padding[0], padding[1], padding[2], padding[3])
            insets
        }
        applyOrientation(PreferenceHelper.getInstance(this).getOrientation())

        setupViews()
        setupObservers()
    }

    private fun applyOrientation(orientation: Int) {
        rotation = if (orientation == OrientationHelper.ORIENTATION_AUTO) 0 else OrientationHelper.rotationDegrees(orientation)
        OrientationHelper.setOrientation(this, orientation)
        ViewCompat.requestApplyInsets(binding.root)
    }

    private fun setupViews() {
        val settings = viewModel.settings.value

        with(binding) {
            sourceRow.setOptions(listOf(getString(R.string.source_web), getString(R.string.source_drive)), settings.sourceType)
            sourceRow.onSelectionChanged = {
                viewModel.updateSettings(sourceType = it)
                bindSourceFields()
            }
            bindSourceFields()
            baseUrlInput.doAfterTextChanged {
                if (bindingFields) return@doAfterTextChanged
                if (isDrive()) viewModel.updateSettings(driveId = it.toString()) else viewModel.updateSettings(baseUrl = it.toString())
            }
            subfolderInput.doAfterTextChanged {
                if (bindingFields) return@doAfterTextChanged
                if (isDrive()) viewModel.updateSettings(drivePath = it.toString()) else viewModel.updateSettings(subfolder = it.toString())
            }

            delayRow.setOptions(delayOptions.map { getString(R.string.seconds_format, it) }, nearestDelayIndex(settings.slideDelay))
            delayRow.onSelectionChanged = { viewModel.updateSettings(slideDelay = delayOptions[it]) }

            carouselRow.setOptions(
                carouselMinutes.map { if (it == 0) getString(R.string.carousel_off) else getString(R.string.minutes_format, it) },
                nearestCarouselIndex(settings.carouselSeconds)
            )
            carouselRow.onSelectionChanged = { viewModel.updateSettings(carouselSeconds = carouselMinutes[it] * 60) }

            transitionRow.setOptions(resources.getStringArray(R.array.transition_options).toList(), settings.transition)
            transitionRow.onSelectionChanged = { viewModel.updateSettings(transition = it) }

            backdropRow.setOptions(listOf(getString(R.string.backdrop_zoom), getString(R.string.backdrop_mirror)), settings.backdrop)
            backdropRow.onSelectionChanged = { viewModel.updateSettings(backdrop = it) }

            val orientationLabels = orientationOptions.map { orientationLabel(it) }
            val orientationIndex = orientationOptions.indexOf(settings.orientation).takeIf { it >= 0 } ?: 0
            orientationRow.setOptions(orientationLabels, orientationIndex)
            orientationRow.onSelectionChanged = {
                val orientation = orientationOptions[it]
                viewModel.updateSettings(orientation = orientation)
                applyOrientation(orientation)
            }

            themeRow.setOptions(listOf(getString(R.string.theme_light), getString(R.string.theme_dark)), if (settings.isDarkMode) 1 else 0)
            themeRow.onSelectionChanged = { viewModel.updateSettings(isDarkMode = it == 1) }

            languageRow.setOptions(
                listOf(
                    R.string.language_auto, R.string.language_en, R.string.language_de, R.string.language_tr,
                    R.string.language_pt, R.string.language_es, R.string.language_fr, R.string.language_it,
                    R.string.language_nl, R.string.language_pl, R.string.language_ru, R.string.language_hr,
                    R.string.language_sr, R.string.language_bs, R.string.language_bg, R.string.language_el,
                    R.string.language_ro, R.string.language_sq, R.string.language_sl
                ).map { getString(it) },
                settings.language
            )
            languageRow.onSelectionChanged = { viewModel.updateSettings(language = it) }

            updateInstalled.text = getString(R.string.update_installed_version, BuildConfig.VERSION_NAME)
            btnCheckUpdate.setOnClickListener { updateViewModel.check() }
            btnInstallUpdate.setOnClickListener { installUpdate() }

            btnRemoteSetup.setOnClickListener { RemoteSetupDialog.show(supportFragmentManager) }
            btnPickFolder.setOnClickListener {
                val source = viewModel.settings.value.toSource()
                if (!source.isConfigured) {
                    Toast.makeText(this@SettingsActivity, R.string.test_no_url, Toast.LENGTH_SHORT).show()
                } else {
                    FolderPickerDialog.show(supportFragmentManager, source) { folder ->
                        subfolderInput.setText(folder)
                    }
                }
            }
            btnTestConnection.setOnClickListener { viewModel.testConnection() }
            btnChangePin.setOnClickListener {
                ChangePinDialog.show(supportFragmentManager, viewModel::verifyCurrentPin) { newPin ->
                    viewModel.updateSettings(pin = newPin)
                    Toast.makeText(this@SettingsActivity, getString(R.string.pin_changed), Toast.LENGTH_SHORT).show()
                }
            }
            btnClearCache.setOnClickListener {
                viewModel.requestCacheClear()
                finish()
            }
            btnCancel.setOnClickListener { finish() }
            btnSave.setOnClickListener { viewModel.saveSettings() }

            aboutText.text = listOf(
                getString(R.string.about_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                getString(R.string.about_author, getString(R.string.about_author_name)),
                getString(R.string.about_repo, getString(R.string.about_repo_url)),
                getString(R.string.about_license),
                getString(R.string.about_contact, getString(R.string.app_contact))
            ).joinToString("\n")
        }
    }

    private fun installUpdate() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !packageManager.canRequestPackageInstalls()) {
            updateViewModel.permissionRequested()
            startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
        } else {
            updateViewModel.install()
        }
    }

    private fun showUpdateState(state: UpdateViewModel.State) {
        with(binding) {
            updateStatus.text = when (state.kind) {
                UpdateViewModel.Kind.IDLE -> ""
                UpdateViewModel.Kind.CHECKING -> getString(R.string.update_checking)
                UpdateViewModel.Kind.UP_TO_DATE -> getString(R.string.update_current, state.detail)
                UpdateViewModel.Kind.AVAILABLE -> getString(R.string.update_available, state.release?.version.orEmpty())
                UpdateViewModel.Kind.NOT_FOUND -> getString(R.string.update_none)
                UpdateViewModel.Kind.CHECK_FAILED -> getString(R.string.update_check_failed, UpdateErrorText.of(this@SettingsActivity, state.error))
                UpdateViewModel.Kind.DOWNLOADING -> getString(R.string.update_downloading, state.percent)
                UpdateViewModel.Kind.VERIFYING -> getString(R.string.update_verifying)
                UpdateViewModel.Kind.INSTALLING -> getString(R.string.update_installing)
                UpdateViewModel.Kind.NEEDS_PERMISSION -> getString(R.string.update_needs_permission)
                UpdateViewModel.Kind.INSTALL_FAILED -> getString(R.string.update_failed, UpdateErrorText.of(this@SettingsActivity, state.error, state.detail))
                UpdateViewModel.Kind.DEBUG_BUILD -> getString(R.string.update_debug_build)
            }
            btnCheckUpdate.isEnabled = !state.busy && state.kind != UpdateViewModel.Kind.DEBUG_BUILD
            btnInstallUpdate.visibility = if (state.canInstall) View.VISIBLE else View.GONE
            btnInstallUpdate.text = getString(R.string.settings_install_update, state.release?.version.orEmpty())
        }
    }

    private fun setupObservers() {
        lifecycleScope.launch {
            updateViewModel.state.collect { showUpdateState(it) }
        }
        lifecycleScope.launch {
            viewModel.testStatus.collect { binding.testStatus.text = it }
        }
        lifecycleScope.launch {
            viewModel.saveResult.collect { saved ->
                if (saved == true) {
                    AppCompatDelegate.setDefaultNightMode(
                        if (viewModel.settings.value.isDarkMode) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
                    )
                    LanguageHelper.apply(AppLanguage.fromId(viewModel.settings.value.language))
                    finish()
                }
            }
        }
    }

    private fun isDrive() = SourceType.fromId(viewModel.settings.value.sourceType) == SourceType.DRIVE

    /** Shows the fields of the chosen source, web server and Google Drive keep their own values. */
    private fun bindSourceFields() {
        val settings = viewModel.settings.value
        val drive = isDrive()
        bindingFields = true
        with(binding) {
            baseUrlLayout.hint = getString(if (drive) R.string.settings_drive_id else R.string.settings_base_url)
            baseUrlLayout.helperText = getString(if (drive) R.string.settings_drive_id_helper else R.string.settings_base_url_helper)
            subfolderLayout.helperText = getString(R.string.settings_folder_helper)
            baseUrlInput.setText(if (drive) settings.driveId else settings.baseUrl)
            subfolderInput.setText(if (drive) settings.drivePath else settings.subfolder)
        }
        bindingFields = false
    }

    private fun nearestCarouselIndex(seconds: Int): Int =
        carouselMinutes.indices.minByOrNull { abs(carouselMinutes[it] * 60 - seconds) } ?: 0

    private fun nearestDelayIndex(seconds: Int): Int =
        delayOptions.indices.minByOrNull { abs(delayOptions[it] - seconds.coerceAtLeast(Constants.MIN_SLIDE_DELAY_SECONDS)) } ?: 0

    private fun orientationLabel(orientation: Int): String = getString(
        when (orientation) {
            OrientationHelper.ORIENTATION_AUTO -> R.string.orientation_auto
            OrientationHelper.ORIENTATION_90 -> R.string.orientation_90
            OrientationHelper.ORIENTATION_180 -> R.string.orientation_180
            OrientationHelper.ORIENTATION_270 -> R.string.orientation_270
            else -> R.string.orientation_landscape
        }
    )
}
