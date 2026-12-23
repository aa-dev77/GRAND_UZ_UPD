package com.grand.uz.game.ui;

import android.app.Activity;
import android.graphics.Rect;
import android.os.Build;
import android.text.InputFilter;
import android.text.InputType;
import android.text.method.PasswordTransformationMethod;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.TextView;

import com.grand.uz.game.R;
import java.util.ArrayList;

public final class CustomKeyboard {
    public interface InputListener { void OnInputEnd(String text); }

    private final Activity activity;
    private final View overlay;
    private final EditText field;
    private final TextView title, send;
    private final View slash, previous, next;
    private final InputMethodManager ime;
    private final ArrayList<String> history = new ArrayList<>();
    private final Rect visible = new Rect();
    private final int[] origin = new int[2];
    private int index;
    private String draft = "";
    private EditText dialogTarget;
    private Runnable confirm;
    private boolean imeSeen;

    public CustomKeyboard(Activity activity) {
        this.activity = activity;
        ime = activity.getSystemService(InputMethodManager.class);
        overlay = activity.getLayoutInflater().inflate(R.layout.layout_keyboard, null);
        activity.addContentView(overlay, new ViewGroup.LayoutParams(-1,-1));
        field = overlay.findViewById(R.id.main_et_input);
        title = overlay.findViewById(R.id.gu_input_title);
        send = overlay.findViewById(R.id.gu_input_send);
        slash = overlay.findViewById(R.id.main_but_input_slash);
        previous = overlay.findViewById(R.id.main_but_input_prev);
        next = overlay.findViewById(R.id.main_but_input_next);
        slash.setOnClickListener(v -> field.getText().insert(Math.max(0,field.getSelectionStart()), "/"));
        previous.setOnClickListener(v -> history(1));
        next.setOnClickListener(v -> history(-1));
        overlay.setOnClickListener(v -> cancel());
        overlay.findViewById(R.id.gu_input_close).setOnClickListener(v -> cancel());
        send.setOnClickListener(v -> submit());
        // Yozilayotgan matn dialogdagi maydonda ham darhol ko'rinsin.
        field.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                if (dialogTarget == null || s == null) return;
                CharSequence target = dialogTarget.getText();
                if (target != null && s.toString().contentEquals(target)) return;
                dialogTarget.setText(s.toString());
            }
            @Override public void afterTextChanged(android.text.Editable e) {}
        });
        field.setOnEditorActionListener((v, action, event) -> {
            if (event != null) {
                if (event.getKeyCode()!=KeyEvent.KEYCODE_ENTER &&
                    event.getKeyCode()!=KeyEvent.KEYCODE_NUMPAD_ENTER) return false;
                if (event.getAction()==KeyEvent.ACTION_DOWN && event.getRepeatCount()==0) submit();
                return true;
            }
            if (action==EditorInfo.IME_ACTION_SEND || action==EditorInfo.IME_ACTION_DONE ||
                action==EditorInfo.IME_ACTION_GO || action==EditorInfo.IME_ACTION_NEXT ||
                action==EditorInfo.IME_NULL) {
                submit();
                return true;
            }
            return false;
        });
        overlay.setOnApplyWindowInsetsListener((view, insets) -> {
            if (IsShowing() && Build.VERSION.SDK_INT>=30) {
                int bottom = insets.getInsets(WindowInsets.Type.ime()).bottom;
                position(bottom);
                if (insets.isVisible(WindowInsets.Type.ime())) imeSeen=true;
                else if (imeSeen && bottom==0) overlay.post(this::checkDismissed);
            }
            return insets;
        });
        overlay.getViewTreeObserver().addOnGlobalLayoutListener(() -> {
            if (!IsShowing()) return;
            WindowInsets insets=overlay.getRootWindowInsets();
            if (Build.VERSION.SDK_INT>=30 && insets!=null) {
                position(insets.getInsets(WindowInsets.Type.ime()).bottom);
            } else {
                overlay.getWindowVisibleDisplayFrame(visible);
                overlay.getLocationOnScreen(origin);
                int covered=origin[1]+overlay.getHeight()-visible.bottom;
                position(Math.max(0,covered));
                if (covered>overlay.getHeight()/5) imeSeen=true;
                else if (imeSeen) cancel();
            }
        });
    }

    private void checkDismissed() {
        WindowInsets insets=overlay.getRootWindowInsets();
        if (Build.VERSION.SDK_INT>=30 && IsShowing() && imeSeen && insets!=null &&
            !insets.isVisible(WindowInsets.Type.ime())) cancel();
    }

    private void position(int bottom) {
        int left=0, right=0;
        WindowInsets insets=overlay.getRootWindowInsets();
        if (Build.VERSION.SDK_INT>=30 && insets!=null) {
            android.graphics.Insets safe=insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            left=safe.left;
            right=safe.right;
            bottom=Math.max(bottom,safe.bottom);
        }
        if (overlay.getPaddingBottom()!=bottom || overlay.getPaddingLeft()!=left || overlay.getPaddingRight()!=right)
            overlay.setPadding(left,0,right,bottom);
    }

    public boolean IsShowing() { return overlay.getVisibility()==View.VISIBLE; }
    public boolean isEditingDialog() { return IsShowing() && dialogTarget!=null; }

    private void history(int step) {
        int target=Math.max(0,Math.min(history.size(),index+step));
        if (target==index) return;
        if (index==0) draft=field.getText().toString();
        index=target;
        setText(index==0 ? draft : history.get(index-1));
    }

    private void setText(String text) {
        field.setText(text);
        field.setSelection(field.length());
    }

    public void ShowInputLayout() {
        if (IsShowing()) {
            if (dialogTarget==null) return;
            dialogTarget=null;
            confirm=null;
            close();
        }
        open(null,false,"",null);
    }

    public void editDialog(EditText target, boolean password, CharSequence caption, Runnable action) {
        if (IsShowing()) cancel();
        open(target,password,caption,action);
    }

    private void open(EditText target, boolean password, CharSequence caption, Runnable action) {
        if (activity.isFinishing() || activity.isDestroyed()) return;
        dialogTarget=target;
        confirm=action;
        boolean chat=target==null;
        index=0;
        imeSeen=false;
        for (View button:new View[]{slash,previous,next}) button.setVisibility(chat?View.VISIBLE:View.GONE);
        boolean hasCaption=caption!=null && caption.length()>0;
        title.setVisibility(chat || !hasCaption ? View.GONE : View.VISIBLE);
        title.setText(hasCaption?caption:"");
        send.setText(chat?"Yuborish":"Tasdiqlash");
        field.setHint(chat?"Xabar yoki /buyruq":password?"Parol":"Matn kiriting");
        field.setSingleLine(true);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS |
                (password?InputType.TYPE_TEXT_VARIATION_PASSWORD:InputType.TYPE_TEXT_VARIATION_SHORT_MESSAGE));
        field.setTransformationMethod(password?PasswordTransformationMethod.getInstance():null);
        field.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_FULLSCREEN |
                EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING |
                (chat ? EditorInfo.IME_ACTION_SEND : EditorInfo.IME_ACTION_DONE));
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(chat?144:255)});
        setText(chat?draft:(target.getText()!=null?target.getText().toString():""));
        overlay.setVisibility(View.VISIBLE);
        overlay.bringToFront();
        overlay.requestApplyInsets();
        field.requestFocus();
        field.post(() -> {
            if (!IsShowing() || !field.hasFocus()) return;
            showIme();
        });
        field.postDelayed(() -> {
            if (IsShowing() && field.hasFocus()) showIme();
        }, 180);
    }

    private void showIme() {
        if (Build.VERSION.SDK_INT>=30 && field.getWindowInsetsController()!=null)
            field.getWindowInsetsController().show(WindowInsets.Type.ime());
        ime.showSoftInput(field,InputMethodManager.SHOW_IMPLICIT);
    }

    private void submit() {
        if (!IsShowing()) return;
        String text=field.getText().toString();
        if (dialogTarget!=null) {
            Runnable callback=confirm;
            dialogTarget.setText(text);
            close();
            if (callback!=null) callback.run();
        } else {
            if (text.trim().isEmpty()) { cancel(); return; }
            if (!text.startsWith("/") && (history.isEmpty() || !text.equals(history.get(0)))) {
                history.add(0,text);
                if (history.size()>20) history.remove(20);
            }
            draft="";
            close();
            ((InputListener)activity).OnInputEnd(text);
        }
    }

    public void cancel() {
        if (!IsShowing()) return;
        if (dialogTarget!=null) {
            dialogTarget.setText(field.getText().toString());
            close();
        } else {
            draft=field.getText().toString();
            close();
            ((InputListener)activity).OnInputEnd("");
        }
    }

    public void HideInputLayout() {
        if (IsShowing() && dialogTarget==null) {
            draft=field.getText().toString();
            close();
        }
    }

    public void dismissDialog() {
        if (dialogTarget!=null) close();
    }

    private void close() {
        imeSeen=false;
        overlay.setVisibility(View.GONE);
        ime.hideSoftInputFromWindow(field.getWindowToken(),0);
        field.clearFocus();
        field.setText("");
        field.setTransformationMethod(null);
        title.setText("");
        dialogTarget=null;
        confirm=null;
    }
}
