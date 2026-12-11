package com.hazuni.secret.nativeapp;

import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.activity.OnBackPressedCallback;

import java.security.GeneralSecurityException;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class MainActivity extends ComponentActivity {
    private static final int PURPLE = Color.rgb(128, 100, 207);
    private static final int PURPLE_DARK = Color.rgb(101, 72, 181);
    private static final int INK = Color.rgb(23, 19, 34);
    private static final int MUTED = Color.rgb(112, 106, 125);
    private static final int BACKGROUND = Color.rgb(247, 245, 252);
    private static final int WHITE = Color.WHITE;
    private static final String SETTINGS_PREFS = "hazuni_private_settings";

    private enum Screen {
        SETUP,
        HOME,
        PIN,
        VAULT,
        APP_PICKER,
        SECURITY,
        CHANGE_PIN
    }

    private enum Destination {
        VAULT,
        APP_PICKER,
        SECURITY
    }

    private enum HomeActionIcon {
        PHONE_HOME,
        HOME,
        STAR,
        APPS,
        LOCKED_BEAR
    }

    private static final class HomeAction {
        final HomeActionIcon icon;
        final String description;
        final boolean primary;
        final Runnable action;

        HomeAction(HomeActionIcon icon, String description, boolean primary, Runnable action) {
            this.icon = icon;
            this.description = description;
            this.primary = primary;
            this.action = action;
        }
    }

    private static final class AppEntry {
        final String label;
        final String packageName;
        final android.graphics.drawable.Drawable icon;

        AppEntry(String label, String packageName, android.graphics.drawable.Drawable icon) {
            this.label = label;
            this.packageName = packageName;
            this.icon = icon;
        }
    }

    private Screen screen;
    private Destination pendingDestination;
    private PinStorage pinStorage;
    private SharedPreferences settings;
    private boolean lockVaultOnResume;
    private boolean firstSetup;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Window window = getWindow();
        window.setStatusBarColor(BACKGROUND);
        window.setNavigationBarColor(BACKGROUND);
        window.getDecorView().setSystemUiVisibility(
                window.getDecorView().getSystemUiVisibility()
                        | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
                        | View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);

        settings = getSharedPreferences(SETTINGS_PREFS, MODE_PRIVATE);
        pinStorage = new PinStorage(this);
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                handleBack();
            }
        });
        if (pinStorage.hasPin()) {
            showHome();
        } else {
            showSetup();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (lockVaultOnResume && screen == Screen.VAULT) {
            lockVaultOnResume = false;
            showHome();
        } else if (screen == Screen.HOME) {
            showHome();
        }
    }

    @Override
    protected void onStop() {
        if (screen == Screen.VAULT) {
            lockVaultOnResume = true;
        }
        super.onStop();
    }

    private void handleBack() {
        if (screen == Screen.SETUP) {
            return;
        }
        if (screen == Screen.VAULT) {
            showHome();
            return;
        }
        if (screen == Screen.APP_PICKER || screen == Screen.SECURITY || screen == Screen.CHANGE_PIN) {
            showHome();
            return;
        }
        if (screen == Screen.PIN) {
            showHome();
            return;
        }
        moveTaskToBack(true);
    }

    private void showSetup() {
        screen = Screen.SETUP;
        LinearLayout content = createPage(
                "PRIMEIRA CONFIGURAÇÃO",
                "Crie seu PIN",
                "Escolha um PIN de seis dígitos. Ele será protegido pelo Android Keystore e não será enviado a nenhum servidor.");

        EditText pin = addPinField(content, "PIN de 6 dígitos");
        EditText confirmation = addPinField(content, "Confirme o PIN");
        addButton(content, "Continuar", true, () -> {
            String first = pin.getText().toString();
            String second = confirmation.getText().toString();
            if (!first.matches("\\d{6}")) {
                showMessage("O PIN precisa ter exatamente seis dígitos.");
                return;
            }
            if (!first.equals(second)) {
                confirmation.setError("Os PINs não conferem.");
                return;
            }
            try {
                pinStorage.setPin(first.toCharArray());
                firstSetup = true;
                showAppPicker();
            } catch (GeneralSecurityException | IllegalArgumentException e) {
                showMessage("Não foi possível salvar o PIN com segurança. Tente novamente.");
            }
        });
        addNotice(content,
                "Os aplicativos bancários continuam sendo os originais e continuam usando as senhas configuradas por você.");
    }

    private void showHome() {
        screen = Screen.HOME;
        Set<String> hiddenPackages = getHiddenPackages();
        LinearLayout content = createPage(
                "HAZUNI SECRET · TELA INICIAL",
                "Seu espaço pessoal",
                "Aplicativos ocultos nesta tela só aparecem dentro da área privada, após o PIN.");

        boolean defaultLauncher = isDefaultLauncher();
        List<HomeAction> actions = new ArrayList<>();
        actions.add(new HomeAction(HomeActionIcon.PHONE_HOME,
                "Ir para a tela inicial do celular", false, this::openPhoneHome));

        if (!defaultLauncher) {
            addNotice(content,
                    "Para remover os ícones selecionados da gaveta usada no dia a dia, defina o Hazuni Secret como tela inicial padrão. Os ícones ainda podem reaparecer se você trocar de launcher.");
            actions.add(new HomeAction(HomeActionIcon.HOME,
                    "Definir Hazuni Secret como tela inicial", true, this::openHomeSettings));
        } else {
            addNotice(content, "Hazuni Secret está definido como tela inicial. Os apps marcados ficam fora desta lista.");
        }

        actions.add(new HomeAction(HomeActionIcon.STAR,
                "Área privada · exigir PIN", true,
                () -> requestPin(Destination.VAULT)));
        actions.add(new HomeAction(HomeActionIcon.APPS,
                "Gerenciar aplicativos ocultos · PIN", false,
                () -> requestPin(Destination.APP_PICKER)));
        actions.add(new HomeAction(HomeActionIcon.LOCKED_BEAR,
                "Segurança · PIN", false,
                () -> requestPin(Destination.SECURITY)));
        addHomeActionGrid(content, actions);

        addSectionTitle(content, "APLICATIVOS DISPONÍVEIS");
        List<AppEntry> visibleApps = new ArrayList<>();
        for (AppEntry app : getLaunchableApps(false)) {
            if (!hiddenPackages.contains(app.packageName)) {
                visibleApps.add(app);
            }
        }
        if (visibleApps.isEmpty()) {
            addBodyText(content, "Nenhum aplicativo disponível nesta tela.");
        } else {
            addAppGrid(content, visibleApps);
        }
    }

    private void requestPin(Destination destination) {
        pendingDestination = destination;
        showPinEntry();
    }

    private void showPinEntry() {
        screen = Screen.PIN;
        String subtitle = pendingDestination == Destination.VAULT
                ? "Digite o PIN para ver seus aplicativos privados."
                : "Digite o PIN para alterar as configurações protegidas.";
        LinearLayout content = createPage("ACESSO PROTEGIDO", "Digite seu PIN", subtitle);
        EditText pin = addPinField(content, "PIN de 6 dígitos");
        addButton(content, "Desbloquear", true, () -> {
            String value = pin.getText().toString();
            if (!value.matches("\\d{6}")) {
                pin.setError("Digite os seis dígitos.");
                return;
            }
            try {
                PinStorage.Verification result = pinStorage.verify(value.toCharArray());
                if (result == PinStorage.Verification.SUCCESS) {
                    openDestination(pendingDestination);
                } else if (result == PinStorage.Verification.LOCKED) {
                    showMessage("Muitas tentativas. Aguarde "
                            + formatLockTime(pinStorage.getLockRemainingMillis()) + " e tente novamente.");
                    pin.setText("");
                } else {
                    showMessage("PIN incorreto.");
                    pin.setText("");
                }
            } catch (GeneralSecurityException | IllegalArgumentException e) {
                showMessage("Não foi possível validar o PIN protegido pelo Android Keystore.");
            }
        });

        if (settings.getBoolean("biometric_enabled", false)) {
            addButton(content, "Usar biometria", false,
                    () -> authenticateBiometric(pendingDestination));
        }
        addButton(content, "Voltar", false, this::showHome);
    }

    private void openDestination(Destination destination) {
        if (destination == Destination.VAULT) {
            showVault();
        } else if (destination == Destination.APP_PICKER) {
            showAppPicker();
        } else {
            showSecurity();
        }
    }

    private void showVault() {
        screen = Screen.VAULT;
        LinearLayout content = createPage(
                "ÁREA PRIVADA",
                "Aplicativos ocultos",
                "Esta lista só fica visível depois de informar o PIN. Ao sair dela, o acesso será bloqueado novamente.");
        addButton(content, "Adicionar ou remover aplicativos", true, this::showAppPicker);

        List<AppEntry> privateApps = new ArrayList<>();
        Set<String> hidden = getHiddenPackages();
        for (AppEntry app : getLaunchableApps(false)) {
            if (hidden.contains(app.packageName)) {
                privateApps.add(app);
            }
        }
        if (privateApps.isEmpty()) {
            addNotice(content,
                    "Nenhum aplicativo foi selecionado ainda. Use o botão acima para escolher os aplicativos instalados que deseja ocultar nesta tela inicial.");
        } else {
            addAppGrid(content, privateApps);
        }
        addButton(content, "Voltar à tela inicial", false, this::showHome);
    }

    private void showAppPicker() {
        showAppPicker(getHiddenPackages());
    }

    private void showAppPicker(Set<String> selected) {
        screen = Screen.APP_PICKER;
        LinearLayout content = createPage(
                "GERENCIAR ÁREA PRIVADA",
                "Escolha os aplicativos",
                "Escolha um por um ou selecione todos os apps pessoais de uma vez. Eles continuam instalados e não são modificados.");
        addNotice(content,
                "A ocultação vale somente dentro do Hazuni e exige que ele seja a tela inicial padrão. Apps essenciais do sistema permanecem visíveis; Configurações do Android e outros launchers não são afetados.");

        List<AppEntry> apps = getLaunchableApps(true);
        if (apps.isEmpty()) {
            addBodyText(content, "Nenhum aplicativo instalado disponível para seleção.");
        } else {
            addButton(content, "Selecionar todos os apps pessoais", false, () -> {
                boolean allSelected = true;
                for (AppEntry app : apps) {
                    if (!selected.contains(app.packageName)) {
                        allSelected = false;
                        break;
                    }
                }
                if (allSelected) {
                    for (AppEntry app : apps) {
                        selected.remove(app.packageName);
                    }
                } else {
                    for (AppEntry app : apps) {
                        selected.add(app.packageName);
                    }
                }
                showAppPicker(selected);
            });
            addAppRows(content, apps, true, selected);
        }

        addButton(content, "Salvar seleção", true, () -> {
            settings.edit().putStringSet("hidden_packages", new HashSet<>(selected)).apply();
            if (firstSetup) {
                firstSetup = false;
                showHome();
                showMessage("PIN configurado. Defina Hazuni Secret como tela inicial para usar a gaveta privada.");
            } else {
                showVault();
            }
        });
        addButton(content, "Cancelar", false, () -> {
            if (firstSetup) {
                firstSetup = false;
                showHome();
            } else {
                showVault();
            }
        });
    }

    private void showSecurity() {
        screen = Screen.SECURITY;
        LinearLayout content = createPage(
                "PROTEÇÃO",
                "Segurança",
                "O PIN é obrigatório para acessar a área privada. A biometria é opcional e processada pelo Android.");
        addNotice(content, settings.getBoolean("biometric_enabled", false)
                ? "Biometria ativada. O PIN continua disponível como alternativa."
                : "Biometria desativada. O acesso privado usa o PIN de seis dígitos.");
        if (settings.getBoolean("biometric_enabled", false)) {
            addButton(content, "Desativar biometria", false, () -> {
                settings.edit().putBoolean("biometric_enabled", false).apply();
                showSecurity();
            });
        } else {
            addButton(content, "Ativar biometria", true, () -> authenticateBiometricForSetup());
        }
        addButton(content, "Alterar PIN", false, this::showChangePin);
        addButton(content, "Voltar à tela inicial", false, this::showHome);
    }

    private void showChangePin() {
        screen = Screen.CHANGE_PIN;
        LinearLayout content = createPage(
                "ALTERAR CREDENCIAL",
                "Novo PIN",
                "Defina e confirme um novo PIN de seis dígitos.");
        EditText pin = addPinField(content, "Novo PIN");
        EditText confirmation = addPinField(content, "Confirme o novo PIN");
        addButton(content, "Salvar novo PIN", true, () -> {
            String first = pin.getText().toString();
            if (!first.matches("\\d{6}")) {
                pin.setError("O PIN precisa ter seis dígitos.");
                return;
            }
            if (!first.equals(confirmation.getText().toString())) {
                confirmation.setError("Os PINs não conferem.");
                return;
            }
            try {
                pinStorage.setPin(first.toCharArray());
                showSecurity();
                showMessage("PIN alterado.");
            } catch (GeneralSecurityException | IllegalArgumentException e) {
                showMessage("Não foi possível salvar o novo PIN com segurança.");
            }
        });
        addButton(content, "Cancelar", false, this::showSecurity);
    }

    private void authenticateBiometricForSetup() {
        try {
            BiometricPrompt prompt = new BiometricPrompt.Builder(this)
                    .setTitle("Ativar biometria")
                    .setSubtitle("Confirme sua biometria para habilitar o desbloqueio.")
                    .setNegativeButton("Cancelar", getMainExecutor(),
                            (dialog, which) -> { })
                    .build();
            prompt.authenticate(new android.os.CancellationSignal(), getMainExecutor(),
                    new BiometricPrompt.AuthenticationCallback() {
                        @Override
                        public void onAuthenticationSucceeded(
                                BiometricPrompt.AuthenticationResult result) {
                            settings.edit().putBoolean("biometric_enabled", true).apply();
                            showSecurity();
                            showMessage("Biometria ativada.");
                        }

                        @Override
                        public void onAuthenticationError(int errorCode, CharSequence errString) {
                            if (errorCode != BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED
                                    && errString != null) {
                                showMessage(errString.toString());
                            }
                        }
                    });
        } catch (RuntimeException e) {
            showMessage("Não foi possível iniciar a biometria. Verifique as configurações do Android.");
        }
    }

    private void authenticateBiometric(Destination destination) {
        try {
            BiometricPrompt prompt = new BiometricPrompt.Builder(this)
                    .setTitle("Desbloquear Hazuni Secret")
                    .setSubtitle("Confirme sua biometria para abrir a área privada.")
                    .setNegativeButton("Usar PIN", getMainExecutor(),
                            (dialog, which) -> {
                                pendingDestination = destination;
                                showPinEntry();
                            })
                    .build();
            prompt.authenticate(new android.os.CancellationSignal(), getMainExecutor(),
                    new BiometricPrompt.AuthenticationCallback() {
                        @Override
                        public void onAuthenticationSucceeded(
                                BiometricPrompt.AuthenticationResult result) {
                            openDestination(destination);
                        }

                        @Override
                        public void onAuthenticationError(int errorCode, CharSequence errString) {
                            if (errorCode != BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED
                                    && errString != null) {
                                showMessage(errString.toString());
                            }
                        }
                    });
        } catch (RuntimeException e) {
            showMessage("Não foi possível iniciar a biometria. Use o PIN ou confira as configurações do Android.");
        }
    }

    private void openHomeSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
        } catch (RuntimeException e) {
            showMessage("Abra Configurações do Android > Aplicativos padrão > App de início e escolha Hazuni Secret.");
        }
    }

    private void openPhoneHome() {
        Intent homeIntent = new Intent(Intent.ACTION_MAIN);
        homeIntent.addCategory(Intent.CATEGORY_HOME);

        List<ResolveInfo> homeActivities;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            homeActivities = getPackageManager().queryIntentActivities(
                    homeIntent, PackageManager.ResolveInfoFlags.of(0L));
        } else {
            homeActivities = getPackageManager().queryIntentActivities(homeIntent, 0);
        }

        ResolveInfo selectedHome = null;
        ResolveInfo systemHome = null;
        for (ResolveInfo candidate : homeActivities) {
            if (candidate.activityInfo == null
                    || getPackageName().equals(candidate.activityInfo.packageName)) {
                continue;
            }
            if ("com.sec.android.app.launcher".equals(candidate.activityInfo.packageName)) {
                selectedHome = candidate;
                break;
            }
            if (systemHome == null
                    && candidate.activityInfo.applicationInfo != null
                    && (candidate.activityInfo.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0) {
                systemHome = candidate;
            }
            if (selectedHome == null) {
                selectedHome = candidate;
            }
        }
        if (systemHome != null && !"com.sec.android.app.launcher".equals(
                selectedHome == null || selectedHome.activityInfo == null
                        ? null : selectedHome.activityInfo.packageName)) {
            selectedHome = systemHome;
        }

        if (selectedHome == null && isDefaultLauncher()) {
            showMessage("Hazuni Secret está definido como tela inicial e não há outro launcher disponível.");
            return;
        }
        if (selectedHome != null && selectedHome.activityInfo != null) {
            homeIntent.setClassName(
                    selectedHome.activityInfo.packageName, selectedHome.activityInfo.name);
        }
        homeIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        try {
            startActivity(homeIntent);
        } catch (RuntimeException e) {
            showMessage("Não foi possível abrir a tela inicial do celular.");
        }
    }

    private boolean isDefaultLauncher() {
        Intent homeIntent = new Intent(Intent.ACTION_MAIN);
        homeIntent.addCategory(Intent.CATEGORY_HOME);
        ResolveInfo resolved = getPackageManager().resolveActivity(
                homeIntent, PackageManager.MATCH_DEFAULT_ONLY);
        return resolved != null
                && resolved.activityInfo != null
                && getPackageName().equals(resolved.activityInfo.packageName);
    }

    private List<AppEntry> getLaunchableApps(boolean userAppsOnly) {
        Intent query = new Intent(Intent.ACTION_MAIN);
        query.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> results;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            results = getPackageManager().queryIntentActivities(
                    query, PackageManager.ResolveInfoFlags.of(0L));
        } else {
            results = getPackageManager().queryIntentActivities(query, 0);
        }

        Map<String, AppEntry> appsByPackage = new HashMap<>();
        for (ResolveInfo result : results) {
            if (result.activityInfo == null || result.activityInfo.applicationInfo == null) {
                continue;
            }
            String packageName = result.activityInfo.packageName;
            if (getPackageName().equals(packageName)) {
                continue;
            }
            ApplicationInfo info = result.activityInfo.applicationInfo;
            if (userAppsOnly && (info.flags & ApplicationInfo.FLAG_SYSTEM) != 0) {
                continue;
            }
            if (!appsByPackage.containsKey(packageName)) {
                appsByPackage.put(packageName, new AppEntry(
                        result.loadLabel(getPackageManager()).toString(),
                        packageName,
                        result.loadIcon(getPackageManager())));
            }
        }

        List<AppEntry> apps = new ArrayList<>(appsByPackage.values());
        Collator collator = Collator.getInstance(new Locale("pt", "BR"));
        Collections.sort(apps, (left, right) -> collator.compare(left.label, right.label));
        return apps;
    }

    private Set<String> getHiddenPackages() {
        Set<String> saved = settings.getStringSet("hidden_packages", Collections.emptySet());
        return new HashSet<>(saved);
    }

    private void launchApp(AppEntry app) {
        Intent launchIntent = getPackageManager().getLaunchIntentForPackage(app.packageName);
        if (launchIntent == null) {
            showMessage("O Android não disponibilizou um atalho para este aplicativo.");
            return;
        }
        if (screen == Screen.VAULT) {
            lockVaultOnResume = true;
        }
        try {
            startActivity(launchIntent);
        } catch (RuntimeException e) {
            lockVaultOnResume = false;
            showMessage("Não foi possível abrir o aplicativo selecionado.");
        }
    }

    private LinearLayout createPage(String eyebrow, String title, String subtitle) {
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(26), dp(20), dp(34));
        content.setBackgroundColor(BACKGROUND);
        content.setFocusableInTouchMode(true);

        TextView eyebrowView = text(eyebrow, 11, PURPLE_DARK, true);
        content.addView(eyebrowView, marginParams(-1, -2, 0, 0, 0, 10));

        TextView titleView = text(title, 28, INK, true);
        content.addView(titleView, marginParams(-1, -2, 0, 0, 0, 8));

        TextView subtitleView = text(subtitle, 15, MUTED, false);
        subtitleView.setLineSpacing(dp(3), 1f);
        content.addView(subtitleView, marginParams(-1, -2, 0, 0, 0, 18));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BACKGROUND);
        scroll.setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(
                    0,
                    insets.getSystemWindowInsetTop(),
                    0,
                    insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });
        scroll.addView(content);
        setContentView(scroll);
        return content;
    }

    private EditText addPinField(LinearLayout parent, String hint) {
        EditText field = new EditText(this);
        field.setSingleLine(true);
        field.setHint(hint);
        field.setTextSize(17);
        field.setTextColor(INK);
        field.setHintTextColor(MUTED);
        field.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(6)});
        field.setPadding(dp(16), dp(12), dp(16), dp(12));
        field.setBackground(roundRect(WHITE, dp(13), Color.rgb(230, 225, 238)));
        parent.addView(field, marginParams(-1, dp(54), 0, 0, 0, 12));
        return field;
    }

    private void addButton(LinearLayout parent, String label, boolean primary, Runnable action) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextSize(14);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setAllCaps(false);
        button.setTextColor(primary ? WHITE : PURPLE_DARK);
        button.setBackground(roundRect(primary ? PURPLE : WHITE, dp(14),
                primary ? PURPLE : Color.rgb(227, 220, 239)));
        button.setMinHeight(dp(50));
        button.setPadding(dp(14), dp(8), dp(14), dp(8));
        button.setOnClickListener(view -> action.run());
        parent.addView(button, marginParams(-1, -2, 0, 0, 0, 10));
    }

    private void addHomeActionGrid(LinearLayout parent, List<HomeAction> actions) {
        final int columns = 3;
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);

        for (int index = 0; index < actions.size(); index++) {
            if (index % columns == 0) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                grid.addView(row, marginParams(-1, -2, 0, 0, 0, 8));

                int rowEnd = Math.min(index + columns, actions.size());
                for (int actionIndex = index; actionIndex < rowEnd; actionIndex++) {
                    HomeAction action = actions.get(actionIndex);
                    FrameLayout button = new FrameLayout(this);
                    button.setBackground(roundRect(
                            action.primary ? PURPLE : WHITE,
                            dp(18),
                            action.primary ? PURPLE : Color.rgb(227, 220, 239)));
                    button.setContentDescription(action.description);
                    button.setTooltipText(action.description);
                    button.setFocusable(true);
                    button.setClickable(true);
                    button.setOnClickListener(view -> action.action.run());

                    ActionIconView iconView = new ActionIconView(
                            action.icon,
                            action.primary ? WHITE : PURPLE_DARK,
                            action.primary ? PURPLE : WHITE);
                    FrameLayout.LayoutParams iconParams = new FrameLayout.LayoutParams(
                            dp(32), dp(32), Gravity.CENTER);
                    button.addView(iconView, iconParams);

                    LinearLayout.LayoutParams buttonParams =
                            new LinearLayout.LayoutParams(0, dp(64), 1f);
                    buttonParams.setMargins(dp(5), 0, dp(5), 0);
                    row.addView(button, buttonParams);
                }
                for (int empty = rowEnd - index; empty < columns; empty++) {
                    View spacer = new View(this);
                    row.addView(spacer, new LinearLayout.LayoutParams(0, dp(64), 1f));
                }
                index = rowEnd - 1;
            }
        }
        parent.addView(grid, marginParams(-1, -2, 0, 0, 0, 12));
    }

    private final class ActionIconView extends View {
        private final HomeActionIcon icon;
        private final int iconColor;
        private final int surfaceColor;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        ActionIconView(HomeActionIcon icon, int iconColor, int surfaceColor) {
            super(MainActivity.this);
            this.icon = icon;
            this.iconColor = iconColor;
            this.surfaceColor = surfaceColor;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            canvas.save();
            canvas.scale(getWidth() / 32f, getHeight() / 32f);
            paint.setColor(iconColor);
            paint.setStrokeWidth(2.2f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);

            switch (icon) {
                case PHONE_HOME:
                    drawPhoneHome(canvas);
                    break;
                case HOME:
                    drawHome(canvas);
                    break;
                case STAR:
                    drawStar(canvas);
                    break;
                case APPS:
                    drawApps(canvas);
                    break;
                case LOCKED_BEAR:
                    drawLockedBear(canvas);
                    break;
                default:
                    break;
            }
            canvas.restore();
        }

        private void drawHome(Canvas canvas) {
            paint.setStyle(Paint.Style.STROKE);
            Path roof = new Path();
            roof.moveTo(4, 15);
            roof.lineTo(16, 5);
            roof.lineTo(28, 15);
            canvas.drawPath(roof, paint);
            canvas.drawLine(8, 13, 8, 27, paint);
            canvas.drawLine(24, 13, 24, 27, paint);
            canvas.drawLine(8, 27, 24, 27, paint);
            canvas.drawRect(14, 19, 19, 27, paint);
            paint.setStyle(Paint.Style.FILL);
        }

        private void drawPhoneHome(Canvas canvas) {
            paint.setStyle(Paint.Style.STROKE);
            Path phone = new Path();
            phone.addRoundRect(7, 2, 25, 30, 3.5f, 3.5f, Path.Direction.CW);
            canvas.drawPath(phone, paint);
            canvas.drawLine(13, 5, 19, 5, paint);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(16, 26, 1.2f, paint);
        }

        private void drawStar(Canvas canvas) {
            Path star = new Path();
            for (int point = 0; point < 10; point++) {
                double angle = -Math.PI / 2 + point * Math.PI / 5;
                float radius = point % 2 == 0 ? 12 : 5.3f;
                float x = 16 + (float) Math.cos(angle) * radius;
                float y = 16 + (float) Math.sin(angle) * radius;
                if (point == 0) {
                    star.moveTo(x, y);
                } else {
                    star.lineTo(x, y);
                }
            }
            star.close();
            paint.setStyle(Paint.Style.FILL);
            canvas.drawPath(star, paint);
        }

        private void drawApps(Canvas canvas) {
            paint.setStyle(Paint.Style.FILL);
            canvas.drawRoundRect(4, 4, 14, 14, 2.5f, 2.5f, paint);
            canvas.drawRoundRect(18, 4, 28, 14, 2.5f, 2.5f, paint);
            canvas.drawRoundRect(4, 18, 14, 28, 2.5f, 2.5f, paint);
            canvas.drawRoundRect(18, 18, 28, 28, 2.5f, 2.5f, paint);
        }

        private void drawLockedBear(Canvas canvas) {
            paint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(8, 8, 4.5f, paint);
            canvas.drawCircle(21, 8, 4.5f, paint);
            canvas.drawCircle(14.5f, 15, 11, paint);

            paint.setColor(surfaceColor);
            canvas.drawCircle(8, 8, 2, paint);
            canvas.drawCircle(21, 8, 2, paint);
            canvas.drawCircle(14.5f, 18, 4.5f, paint);

            paint.setColor(iconColor);
            canvas.drawCircle(11, 13, 1, paint);
            canvas.drawCircle(18, 13, 1, paint);
            canvas.drawCircle(14.5f, 17, 1.2f, paint);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2);
            canvas.drawRoundRect(19, 19, 29, 28, 1.8f, 1.8f, paint);
            Path shackle = new Path();
            shackle.moveTo(21, 20);
            shackle.lineTo(21, 17);
            shackle.cubicTo(21, 13, 27, 13, 27, 17);
            shackle.lineTo(27, 20);
            canvas.drawPath(shackle, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(surfaceColor);
            canvas.drawCircle(24, 23, 1, paint);
            canvas.drawRect(23.5f, 23, 24.5f, 25.5f, paint);
        }

    }

    private void addNotice(LinearLayout parent, String message) {
        TextView notice = text(message, 13, PURPLE_DARK, false);
        notice.setLineSpacing(dp(3), 1f);
        notice.setPadding(dp(15), dp(14), dp(15), dp(14));
        notice.setBackground(roundRect(Color.rgb(241, 236, 251), dp(14), Color.rgb(232, 224, 245)));
        parent.addView(notice, marginParams(-1, -2, 0, 2, 0, 14));
    }

    private void addSectionTitle(LinearLayout parent, String title) {
        TextView heading = text(title, 11, PURPLE_DARK, true);
        parent.addView(heading, marginParams(-1, -2, 0, 12, 0, 8));
    }

    private void addBodyText(LinearLayout parent, String message) {
        TextView body = text(message, 14, MUTED, false);
        body.setPadding(dp(2), dp(8), dp(2), dp(12));
        parent.addView(body, marginParams(-1, -2, 0, 0, 0, 10));
    }

    private void addAppRows(
            LinearLayout parent,
            List<AppEntry> apps,
            boolean selectable,
            Set<String> selectedPackages) {
        for (AppEntry app : apps) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), dp(7), dp(10), dp(7));
            row.setBackground(roundRect(WHITE, dp(13), Color.rgb(238, 234, 244)));
            LinearLayout.LayoutParams rowParams = marginParams(-1, dp(62), 0, 0, 0, 7);

            ImageView icon = new ImageView(this);
            icon.setImageDrawable(app.icon);
            row.addView(icon, new LinearLayout.LayoutParams(dp(42), dp(42)));

            TextView label = text(app.label, 14, INK, true);
            label.setSingleLine(true);
            label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(0, -2, 1f);
            labelParams.setMargins(dp(12), 0, dp(8), 0);
            row.addView(label, labelParams);

            if (selectable) {
                CheckBox checkBox = new CheckBox(this);
                checkBox.setButtonTintList(android.content.res.ColorStateList.valueOf(PURPLE));
                checkBox.setChecked(selectedPackages.contains(app.packageName));
                checkBox.setContentDescription("Ocultar " + app.label + " nesta tela inicial");
                checkBox.setOnCheckedChangeListener((button, checked) -> {
                    if (checked) {
                        selectedPackages.add(app.packageName);
                    } else {
                        selectedPackages.remove(app.packageName);
                    }
                });
                row.addView(checkBox, new LinearLayout.LayoutParams(dp(42), dp(48)));
            } else {
                row.setContentDescription("Abrir " + app.label);
                row.setOnClickListener(view -> launchApp(app));
            }
            parent.addView(row, rowParams);
        }
    }

    private void addAppGrid(LinearLayout parent, List<AppEntry> apps) {
        final int columns = 4;
        LinearLayout row = null;
        for (int index = 0; index < apps.size(); index++) {
            if (index % columns == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.TOP);
                parent.addView(row, marginParams(-1, -2, 0, 0, 0, 8));
            }

            AppEntry app = apps.get(index);
            LinearLayout tile = new LinearLayout(this);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setGravity(Gravity.CENTER_HORIZONTAL);
            tile.setPadding(dp(4), dp(8), dp(4), dp(8));
            tile.setMinimumHeight(dp(88));
            tile.setContentDescription("Abrir " + app.label);
            tile.setFocusable(true);
            tile.setClickable(true);
            tile.setOnClickListener(view -> launchApp(app));

            ImageView icon = new ImageView(this);
            icon.setImageDrawable(app.icon);
            tile.addView(icon, new LinearLayout.LayoutParams(dp(48), dp(48)));

            TextView label = text(app.label, 11, INK, false);
            label.setGravity(Gravity.CENTER);
            label.setMaxLines(2);
            label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams labelParams = marginParams(-1, -2, 0, 5, 0, 0);
            tile.addView(label, labelParams);

            LinearLayout.LayoutParams tileParams = new LinearLayout.LayoutParams(0, -2, 1f);
            row.addView(tile, tileParams);
        }
        int remainder = apps.size() % columns;
        if (remainder != 0 && row != null) {
            for (int index = remainder; index < columns; index++) {
                row.addView(new View(this), new LinearLayout.LayoutParams(0, dp(88), 1f));
            }
        }
    }

    private TextView text(String value, int sizeSp, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(sizeSp);
        view.setTextColor(color);
        view.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        return view;
    }

    private GradientDrawable roundRect(int color, int radius, int strokeColor) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(radius);
        if (strokeColor != color) {
            shape.setStroke(dp(1), strokeColor);
        }
        return shape;
    }

    private LinearLayout.LayoutParams marginParams(
            int width, int height, int left, int top, int right, int bottom) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(width, height);
        params.setMargins(dp(left), dp(top), dp(right), dp(bottom));
        return params;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private String formatLockTime(long milliseconds) {
        long seconds = Math.max(1L, (milliseconds + 999L) / 1000L);
        return seconds + " segundos";
    }

    private void showMessage(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }
}
