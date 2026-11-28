package it.fabio.calcolatrice;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * Calcolatrice dall'aspetto normale con un "Toxic force" nascosto.
 *
 * Uso segreto:
 *  - TIENI PREMUTO il tasto "+" invece di toccarlo: si arma il force.
 *    Da quel momento, qualsiasi cifra venga premuta, compaiono le cifre
 *    della differenza che porta il totale al numero obiettivo
 *    (data + ora, oppure un numero personalizzato).
 *  - Col force armato funzionano solo le cifre. TIENI PREMUTO "=" per il
 *    risultato (le cifre mancanti si completano da sole) oppure
 *    TIENI PREMUTO "AC" per annullare e tornare alla calcolatrice normale.
 *  - TIENI PREMUTO il display per aprire le impostazioni segrete.
 */
public class MainActivity extends Activity {

    private static final String PLUS = "+", MINUS = "−", TIMES = "×", DIVIDE = "÷";

    private static final String[] FORMATS = {"ddMMyyyyHHmm", "ddMMyyHHmm", "HHmmddMMyyyy", "ddMMHHmm"};
    private static final String[] FORMAT_LABELS = {
            "GGMMAAAAHHMM  (es. 281120261650)",
            "GGMMAAHHMM  (es. 2811261650)",
            "HHMMGGMMAAAA  (es. 165028112026)",
            "GGMMHHMM  (es. 28111650)"};

    private static final int BG = Color.parseColor("#101418");
    private static final int KEY_NUM = Color.parseColor("#2A3036");
    private static final int KEY_FN = Color.parseColor("#3D4A52");
    private static final int KEY_OP = Color.parseColor("#2F5F55");
    private static final int KEY_EQ = Color.parseColor("#7FD8BE");

    private final List<String> tokens = new ArrayList<>();
    private boolean justEvaluated = false;
    private boolean error = false;

    // stato del force
    private boolean armed = false;
    private String forceDigits = "";
    private int forceIdx = 0;

    private TextView exprView, historyView;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("magia", MODE_PRIVATE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        setContentView(buildUi());
        render();
    }

    // ------------------------------------------------------------------ UI

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(12), dp(12), dp(12), dp(16));

        LinearLayout display = new LinearLayout(this);
        display.setOrientation(LinearLayout.VERTICAL);
        display.setGravity(Gravity.BOTTOM | Gravity.END);
        display.setPadding(dp(12), dp(12), dp(12), dp(20));

        historyView = new TextView(this);
        historyView.setTextColor(Color.parseColor("#8A9399"));
        historyView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        historyView.setGravity(Gravity.END);
        historyView.setSingleLine(true);
        historyView.setEllipsize(android.text.TextUtils.TruncateAt.START);

        exprView = new TextView(this);
        exprView.setTextColor(Color.WHITE);
        exprView.setGravity(Gravity.END | Gravity.BOTTOM);
        exprView.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        exprView.setMaxLines(3);
        exprView.setAutoSizeTextTypeUniformWithConfiguration(28, 72, 2, TypedValue.COMPLEX_UNIT_SP);

        display.addView(historyView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        display.addView(exprView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(170)));

        // impostazioni segrete: pressione lunga sul display
        display.setOnLongClickListener(v -> {
            showSettings();
            return true;
        });

        root.addView(display, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        String[][] rows = {
                {"AC", "⌫", "%", DIVIDE},
                {"7", "8", "9", TIMES},
                {"4", "5", "6", MINUS},
                {"1", "2", "3", PLUS},
                {"0", ",", "="}};

        for (String[] row : rows) {
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            for (String k : row) {
                float weight = k.equals("0") ? 2f : 1f;
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(76), weight);
                lp.setMargins(dp(5), dp(5), dp(5), dp(5));
                line.addView(makeKey(k), lp);
            }
            root.addView(line);
        }
        return root;
    }

    private TextView makeKey(final String k) {
        TextView b = new TextView(this);
        b.setText(k);
        b.setGravity(Gravity.CENTER);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 30);
        b.setClickable(true);
        b.setFocusable(true);

        int color;
        int textColor = Color.WHITE;
        if (k.equals("=")) { color = KEY_EQ; textColor = Color.parseColor("#00382C"); }
        else if (isOp(k)) color = KEY_OP;
        else if (k.equals("AC") || k.equals("⌫") || k.equals("%")) color = KEY_FN;
        else color = KEY_NUM;
        if (k.equals("AC")) b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);

        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(40));
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(Color.argb(60, 255, 255, 255)), shape, null));
        b.setTextColor(textColor);

        b.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            onKey(k);
        });
        if (k.equals(PLUS)) {
            b.setOnLongClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                onPlusLong();
                return true;
            });
        } else if (k.equals("=") || k.equals("AC")) {
            // pressione lunga: funziona sempre, anche col force armato
            b.setOnLongClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                if (k.equals("=")) {
                    if (error) resetAll();
                    equals();
                } else {
                    resetAll();
                    historyView.setText("");
                }
                render();
                return true;
            });
        }
        return b;
    }

    // ---------------------------------------------------------------- logica

    private static boolean isOp(String s) {
        return s.equals(PLUS) || s.equals(MINUS) || s.equals(TIMES) || s.equals(DIVIDE);
    }

    private String last() {
        return tokens.isEmpty() ? null : tokens.get(tokens.size() - 1);
    }

    private void setLast(String s) {
        tokens.set(tokens.size() - 1, s);
    }

    private void onKey(String k) {
        // col force armato lo spettatore può premere solo le cifre:
        // operatori, virgola, %, cancella, AC e = (tocco breve) vengono ignorati.
        // "=" e AC funzionano solo con la pressione lunga.
        if (armed && !Character.isDigit(k.charAt(0))) return;
        if (error && !k.equals("AC")) resetAll();
        switch (k) {
            case "AC": resetAll(); historyView.setText(""); break;
            case "⌫": backspace(); break;
            case "%": percent(); break;
            case "=": equals(); break;
            case ",": dot(); break;
            default:
                if (isOp(k)) op(k); else digit(k);
        }
        render();
    }

    private void resetAll() {
        tokens.clear();
        justEvaluated = false;
        error = false;
        armed = false;
        forceDigits = "";
        forceIdx = 0;
    }

    private void digit(String d) {
        if (armed) {
            if (forceIdx < forceDigits.length()) {
                String c = String.valueOf(forceDigits.charAt(forceIdx++));
                if (isOp(last())) tokens.add(c); else setLast(last() + c);
            }
            return;
        }
        if (justEvaluated) { tokens.clear(); justEvaluated = false; historyView.setText(""); }
        String l = last();
        if (l == null || isOp(l)) {
            tokens.add(d);
        } else {
            if (l.replace(".", "").replace("-", "").length() >= 15) return;
            if (l.equals("0")) setLast(d);
            else if (l.equals("-0")) setLast("-" + d);
            else setLast(l + d);
        }
    }

    private void dot() {
        if (armed) return;
        if (justEvaluated) { tokens.clear(); justEvaluated = false; historyView.setText(""); }
        String l = last();
        if (l == null || isOp(l)) tokens.add("0.");
        else if (!l.contains(".")) setLast(l + ".");
    }

    private void op(String o) {
        if (armed) return;
        justEvaluated = false;
        String l = last();
        if (l == null) {
            if (o.equals(MINUS)) { tokens.add("-0"); return; }
            tokens.add("0");
        } else if (isOp(l)) {
            setLast(o);
            return;
        } else if (l.endsWith(".")) {
            setLast(l.substring(0, l.length() - 1));
        }
        tokens.add(o);
    }

    private void onPlusLong() {
        if (error) resetAll();
        if (armed) return;
        op(PLUS);
        // calcola il totale di quanto scritto finora
        List<String> before = new ArrayList<>(tokens.subList(0, tokens.size() - 1));
        BigDecimal total;
        try {
            total = evaluate(before);
        } catch (ArithmeticException e) {
            render();
            return;
        }
        BigDecimal target = computeTarget();
        BigDecimal diff = target.subtract(total);
        if (diff.signum() > 0) {
            forceDigits = diff.stripTrailingZeros().toPlainString();
            forceIdx = 0;
            armed = true;
        }
        render();
    }

    private void backspace() {
        if (justEvaluated) return;
        String l = last();
        if (l == null) return;
        if (armed) {
            if (forceIdx == 0) {           // annulla il force togliendo il "+"
                if (isOp(l)) tokens.remove(tokens.size() - 1);
                armed = false;
                return;
            }
            forceIdx--;
        }
        if (isOp(l) || l.length() <= 1 || l.equals("-0")) {
            tokens.remove(tokens.size() - 1);
        } else {
            String n = l.substring(0, l.length() - 1);
            if (n.equals("-")) tokens.remove(tokens.size() - 1); else setLast(n);
        }
    }

    private void percent() {
        if (armed) return;
        String l = last();
        if (l == null || isOp(l)) return;
        BigDecimal v = new BigDecimal(l.endsWith(".") ? l.substring(0, l.length() - 1) : l)
                .divide(BigDecimal.valueOf(100), MathContext.DECIMAL64);
        setLast(clean(v));
        justEvaluated = false;
    }

    private void equals() {
        if (armed) {
            // completa il numero "casuale" con tutte le cifre mancanti
            String rest = forceDigits.substring(forceIdx);
            if (!rest.isEmpty()) {
                if (isOp(last())) tokens.add(rest); else setLast(last() + rest);
            }
            armed = false;
        }
        if (tokens.isEmpty()) return;
        if (isOp(last())) tokens.remove(tokens.size() - 1);
        if (tokens.size() < 2) return;
        String shown = renderTokens(tokens);
        try {
            BigDecimal r = evaluate(tokens);
            tokens.clear();
            tokens.add(clean(r));
            historyView.setText(shown + " =");
            justEvaluated = true;
        } catch (ArithmeticException e) {
            error = true;
            historyView.setText(shown + " =");
        }
    }

    private static String clean(BigDecimal v) {
        if (v.scale() > 10) v = v.setScale(10, RoundingMode.HALF_UP);
        v = v.stripTrailingZeros();
        if (v.signum() == 0) return "0";
        return v.toPlainString();
    }

    private static BigDecimal num(String s) {
        if (s.endsWith(".")) s = s.substring(0, s.length() - 1);
        return new BigDecimal(s);
    }

    /** Valuta rispettando la precedenza di × e ÷ su + e −. */
    private static BigDecimal evaluate(List<String> t) {
        if (t.isEmpty()) return BigDecimal.ZERO;
        List<BigDecimal> terms = new ArrayList<>();
        List<String> ops = new ArrayList<>();
        BigDecimal cur = num(t.get(0));
        for (int i = 1; i + 1 < t.size(); i += 2) {
            String o = t.get(i);
            BigDecimal n = num(t.get(i + 1));
            if (o.equals(TIMES)) cur = cur.multiply(n);
            else if (o.equals(DIVIDE)) {
                if (n.signum() == 0) throw new ArithmeticException("div0");
                cur = cur.divide(n, MathContext.DECIMAL64);
            } else {
                terms.add(cur);
                ops.add(o);
                cur = n;
            }
        }
        terms.add(cur);
        BigDecimal res = terms.get(0);
        for (int i = 0; i < ops.size(); i++) {
            res = ops.get(i).equals(PLUS) ? res.add(terms.get(i + 1)) : res.subtract(terms.get(i + 1));
        }
        return res;
    }

    private BigDecimal computeTarget() {
        String custom = prefs.getString("custom", "").trim();
        if (!custom.isEmpty()) {
            try {
                return new BigDecimal(custom);
            } catch (NumberFormatException ignored) { }
        }
        return new BigDecimal(targetDateString());
    }

    private String targetDateString() {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.MINUTE, prefs.getInt("offset", 1));
        String fmt = FORMATS[Math.max(0, Math.min(FORMATS.length - 1, prefs.getInt("format", 3)))];
        return new SimpleDateFormat(fmt, Locale.ITALY).format(c.getTime());
    }

    // ------------------------------------------------------------ rendering

    private String formatNumber(String s) {
        boolean group = prefs.getBoolean("group", false);
        boolean neg = s.startsWith("-");
        if (neg) s = s.substring(1);
        String intPart = s, dec = null;
        int p = s.indexOf('.');
        if (p >= 0) { intPart = s.substring(0, p); dec = s.substring(p + 1); }
        if (group && intPart.length() > 3) {
            StringBuilder sb = new StringBuilder();
            int cnt = 0;
            for (int i = intPart.length() - 1; i >= 0; i--) {
                sb.append(intPart.charAt(i));
                if (++cnt % 3 == 0 && i > 0) sb.append('.');
            }
            intPart = sb.reverse().toString();
        }
        return (neg ? "-" : "") + intPart + (dec != null ? "," + dec : "");
    }

    private String renderTokens(List<String> t) {
        StringBuilder sb = new StringBuilder();
        for (String s : t) sb.append(isOp(s) ? s : formatNumber(s));
        return sb.toString();
    }

    private void render() {
        if (error) { exprView.setText("Errore"); return; }
        exprView.setText(tokens.isEmpty() ? "0" : renderTokens(tokens));
    }

    // ------------------------------------------------------ impostazioni

    private void showSettings() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), dp(8));
        scroll.addView(box);

        TextView next = new TextView(this);
        next.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        String custom = prefs.getString("custom", "").trim();
        next.setText("Numero obiettivo adesso: " + (custom.isEmpty() ? targetDateString() : custom)
                + "\n\nForce: tieni premuto \"+\".\n");
        box.addView(next);

        TextView l1 = new TextView(this);
        l1.setText("Formato data/ora:");
        box.addView(l1);
        RadioGroup rg = new RadioGroup(this);
        for (int i = 0; i < FORMAT_LABELS.length; i++) {
            RadioButton rb = new RadioButton(this);
            rb.setText(FORMAT_LABELS[i]);
            rb.setId(1000 + i);
            rg.addView(rb);
        }
        rg.check(1000 + prefs.getInt("format", 3));
        box.addView(rg);

        TextView l2 = new TextView(this);
        l2.setText("\nMinuti di anticipo (quanto dopo il force avviene la rivelazione):");
        box.addView(l2);
        EditText offset = new EditText(this);
        offset.setInputType(InputType.TYPE_CLASS_NUMBER);
        offset.setText(String.valueOf(prefs.getInt("offset", 1)));
        box.addView(offset);

        TextView l3 = new TextView(this);
        l3.setText("\nNumero personalizzato (se compilato sostituisce data/ora):");
        box.addView(l3);
        EditText customField = new EditText(this);
        customField.setInputType(InputType.TYPE_CLASS_NUMBER);
        customField.setText(custom);
        customField.setHint("vuoto = usa data e ora");
        box.addView(customField);

        Switch group = new Switch(this);
        group.setText("Separatore delle migliaia (1.234.567)");
        group.setChecked(prefs.getBoolean("group", false));
        box.addView(group);

        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Impostazioni")
                .setView(scroll)
                .setPositiveButton("Salva", (d, w) -> {
                    int off;
                    try { off = Integer.parseInt(offset.getText().toString().trim()); }
                    catch (NumberFormatException e) { off = 1; }
                    int sel = rg.getCheckedRadioButtonId() - 1000;
                    prefs.edit()
                            .putInt("format", (sel >= 0 && sel < FORMATS.length) ? sel : 3)
                            .putInt("offset", Math.max(0, off))
                            .putString("custom", customField.getText().toString().trim())
                            .putBoolean("group", group.isChecked())
                            .apply();
                    render();
                })
                .setNegativeButton("Annulla", null)
                .show();
    }
}
