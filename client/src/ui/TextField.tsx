// TextField (DESIGN.md): a one-line input on `card`, radius `chip`, the label above in `ink-soft`, the placeholder in
// `ink-faint`, the error below in `terracotta` — the mockup sheet's `.field`. The multiline variant is for pasting a
// saved model answer: at least six lines tall, text from the top, scrolls inside. The error is a sentence the screen
// gives; this component decides nothing. With maxLength, lengthNote shows «9 500 / 10 000» right-aligned under the
// field near the limit. React Native's TextInput, tokens only. Draft — вид проверяет Aika.
import { StyleSheet, Text, TextInput, View } from 'react-native';
import { lengthNote } from './textField.ts';
import { tokens } from './tokens.ts';

/** The multiline variant is at least this many lines of `md` text tall. */
const MULTILINE_LINES = 6;
/** Line height of `md` text: the body font's usual 4/3 of its size, rounded to whole points. */
const LINE = Math.round((tokens.font.size.md * 4) / 3);

export function TextField({
  label,
  value,
  onChange,
  placeholder,
  error,
  multiline = false,
  maxLength,
  editable = true,
}: {
  label: string;
  value: string;
  onChange: (text: string) => void;
  placeholder?: string;
  error?: string | null;
  multiline?: boolean;
  maxLength?: number;
  editable?: boolean;
}) {
  const note = lengthNote(value, maxLength);
  return (
    <View style={styles.field}>
      <Text style={styles.label}>{label}</Text>
      <TextInput
        accessibilityLabel={label}
        style={[styles.input, multiline && styles.multiline]}
        value={value}
        onChangeText={onChange}
        placeholder={placeholder}
        placeholderTextColor={tokens.colour['ink-faint']}
        multiline={multiline}
        numberOfLines={multiline ? MULTILINE_LINES : undefined}
        scrollEnabled={multiline}
        textAlignVertical={multiline ? 'top' : 'center'}
        maxLength={maxLength}
        editable={editable}
      />
      {error ? <Text style={styles.error}>{error}</Text> : null}
      {note !== null ? <Text style={styles.note}>{note}</Text> : null}
    </View>
  );
}

const styles = StyleSheet.create({
  field: { gap: tokens.space.xs },
  label: { fontSize: tokens.font.size.xs, fontWeight: '700', color: tokens.colour['ink-soft'] },
  // The sheet's `.in`: an inset 1.5 px outline in `rule`, as Button and Chip draw theirs.
  input: {
    backgroundColor: tokens.colour.card,
    borderRadius: tokens.radius.chip,
    boxShadow: `inset 0 0 0 1.5px ${tokens.colour.rule}`,
    paddingVertical: tokens.space.sm,
    paddingHorizontal: tokens.space.md,
    fontSize: tokens.font.size.md,
    lineHeight: LINE,
    color: tokens.colour.ink,
  },
  multiline: {
    minHeight: LINE * MULTILINE_LINES + tokens.space.sm * 2,
    textAlignVertical: 'top',
  },
  error: { fontSize: tokens.font.size.xs, fontWeight: '700', color: tokens.colour.terracotta },
  note: { fontSize: tokens.font.size.xs, color: tokens.colour['ink-faint'], textAlign: 'right' },
});
