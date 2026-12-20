// Route `add` (WR-152): add an item from a pasted saved model answer. Draft — вид проверяет Aika: built only from
// DESIGN.md components with its tokens. Version 1 makes no model call: the person pastes what a model answered, the
// server reads it (`POST /cards/parse`), the person corrects the draft and the server decides whether the card is
// complete (`POST /items`, domain `ConfirmCard`). The client never pre-checks completeness and never fills an unknown
// field (intent 01, invariant 5); the body and the field errors are `addItem.ts`'s.
// WR-158: after a successful add the screen asks the server how many similar items are already owned
// (`GET /items/{id}/similar`) and, when there are some, shows the server's number in words for `NOTE_MS` before
// moving on to the new item. No sentence, a failed call or `known: false` moves on at once; the add is never undone.
import { useEffect, useRef, useState } from 'react';
import { ScrollView, type ScrollViewInstance, StyleSheet, Text, View } from 'react-native';
import { type CardKey, type ParsedCard, parseCard } from '../api/cards.ts';
import { addItem } from '../api/items.ts';
import { getSimilar, similarText } from '../api/similar.ts';
import { addBody, type ChipKey, type Chosen, choices, draftValue, fieldErrors, toggled } from '../addItem.ts';
import { failureText } from '../builder.ts';
import { draftRows } from '../cardDraft.ts';
import { API_URL } from '../config.ts';
import { label } from '../labels.ts';
import type { ScreenProps } from '../nav.ts';
import { whileAlive } from '../newCollection.ts';
import { Button } from '../ui/Button.tsx';
import { Chip } from '../ui/Chip.tsx';
import { ScreenTitle } from '../ui/ScreenTitle.tsx';
import { SectionTitle } from '../ui/SectionTitle.tsx';
import { TextField } from '../ui/TextField.tsx';
import { tokens } from '../ui/tokens.ts';

/** As much text as `POST /cards/parse` accepts (`answer.maxLength` of the contract). */
const ANSWER_MAX = 10_000;

/** How long the «У тебя уже есть N похожих вещей» sentence stays on the screen before the new item opens. */
const NOTE_MS = 2500;

export function AddItem({ back, reset }: ScreenProps) {
  const [answer, setAnswer] = useState('');
  const [result, setResult] = useState<ParsedCard | null>(null);
  const [chosen, setChosen] = useState<Chosen>({});
  const [errors, setErrors] = useState<Partial<Record<CardKey, string>>>({});
  const [topError, setTopError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [note, setNote] = useState<string | null>(null);
  const noteTimer = useRef<ReturnType<typeof setTimeout> | null>(null);
  const scroll = useRef<ScrollViewInstance>(null);
  // False once the screen is gone: a reply that lands later is dropped (`whileAlive`, as on `collection-new`).
  const alive = useRef(true);
  useEffect(() => {
    alive.current = true;
    return () => {
      alive.current = false;
      if (noteTimer.current !== null) clearTimeout(noteTimer.current);
    };
  }, []);
  const isAlive = () => alive.current;

  const parse = () => {
    if (busy) return;
    setBusy(true);
    setTopError(null);
    parseCard(API_URL, answer)
      .then(
        whileAlive(isAlive, (r: ParsedCard) => {
          setResult(r);
          setChosen({});
          setErrors({});
          setBusy(false);
        }),
      )
      .catch(
        whileAlive(isAlive, (e: unknown) => {
          setTopError(failureText(e));
          setBusy(false);
        }),
      );
  };

  const add = () => {
    if (busy || result === null) return;
    setBusy(true);
    setTopError(null);
    setErrors({});
    addItem(API_URL, addBody(result, chosen))
      .then(
        whileAlive(isAlive, (item) => {
          const open = whileAlive(isAlive, () => reset({ name: 'item', param: item.id }));
          // The add has succeeded: whatever the similar call does, the screen moves on to the new item.
          getSimilar(API_URL, item.id)
            .then((answer) => similarText(answer), () => null)
            .then(
              whileAlive(isAlive, (text: string | null) => {
                if (text === null) return open();
                setNote(text);
                noteTimer.current = setTimeout(open, NOTE_MS);
              }),
            );
        }),
      )
      .catch(
        whileAlive(isAlive, (e: unknown) => {
          const marked = fieldErrors(e);
          setErrors(marked);
          if (Object.keys(marked).length === 0) setTopError(failureText(e));
          setBusy(false);
        }),
      );
  };

  const choose = (next: Chosen) => {
    setChosen((c) => ({ ...c, ...next }));
    setErrors((old) => {
      const rest = { ...old };
      for (const k of Object.keys(next)) delete rest[k as CardKey];
      return rest;
    });
  };

  return (
    <ScrollView
      ref={scroll}
      style={styles.root}
      contentContainerStyle={styles.content}
      testID="screen"
      onContentSizeChange={() => {
        if (note !== null) scroll.current?.scrollToEnd({ animated: true });
      }}
    >
      <View style={styles.header}>
        <Button label="‹" kind="quiet" onPress={back} />
        <View style={styles.title}>
          <ScreenTitle title="Новая вещь" />
        </View>
      </View>
      {topError !== null && <Text style={styles.error}>{topError}</Text>}
      <View style={styles.block}>
        <TextField
          label="Ответ модели"
          value={answer}
          onChange={setAnswer}
          placeholder="Вставьте сюда, что ответила модель"
          multiline
          maxLength={ANSWER_MAX}
          editable={!busy}
        />
      </View>
      <View style={styles.block}>
        <Button label="Разобрать" kind={result === null ? 'primary' : 'quiet'} onPress={parse} />
      </View>

      {result !== null &&
        draftRows(result).map((row) => {
          const touched = chosen[row.key] !== undefined;
          const error = errors[row.key];
          return (
            <View key={row.key}>
              <SectionTitle title={row.title} />
              {row.key === 'name' ? (
                <TextField
                  label={row.title}
                  value={chosen.name ?? result.draft.name ?? ''}
                  onChange={(name) => choose({ name })}
                  error={error ?? null}
                  editable={!busy}
                />
              ) : (
                <ChipRow
                  keyName={row.key}
                  selected={selectedOf(row.key, chosen, result)}
                  onPick={(v) => {
                    if (row.key === 'seasons') {
                      const now = (chosen.seasons ?? result.draft.seasons) as string[];
                      choose({ seasons: toggled(now, v, choices('seasons')) });
                    } else choose({ [row.key]: v });
                  }}
                />
              )}
              {row.key !== 'name' && error !== undefined && <Text style={styles.doubt}>{error}</Text>}
              {!touched && error === undefined && row.doubt !== null && <Text style={styles.doubt}>{row.doubt}</Text>}
            </View>
          );
        })}
      {result !== null && (
        <View style={styles.block}>
          <Button label="Добавить" onPress={add} />
          {/* Below the button just tapped: the screen is scrolled down there, a sentence at the top would be unseen. */}
          {note !== null && <Text style={styles.note}>{note}</Text>}
        </View>
      )}
    </ScrollView>
  );
}

/** The values shown as chosen: the person's choice, else the draft's known value, else none. */
function selectedOf(key: ChipKey, chosen: Chosen, result: ParsedCard): readonly string[] {
  const v = chosen[key] ?? draftValue(result, key);
  return v === undefined ? [] : Array.isArray(v) ? v : [v];
}

function ChipRow({ keyName, selected, onPick }: {
  keyName: ChipKey;
  selected: readonly string[];
  onPick: (value: string) => void;
}) {
  return (
    <View style={styles.chips}>
      {choices(keyName).map((v) => (
        <Chip key={v} label={label(keyName, v)} selected={selected.includes(v)} onPress={() => onPick(v)} />
      ))}
    </View>
  );
}

const styles = StyleSheet.create({
  root: { flex: 1 },
  content: { paddingBottom: tokens.space.lg },
  header: { flexDirection: 'row', alignItems: 'center', gap: tokens.space.sm },
  title: { flex: 1 },
  block: { marginTop: tokens.space.md },
  chips: { flexDirection: 'row', flexWrap: 'wrap', gap: tokens.space.sm },
  doubt: { marginTop: tokens.space.xs, fontSize: tokens.font.size.sm, color: tokens.colour.terracotta },
  note: { marginTop: tokens.space.sm, fontSize: tokens.font.size.sm, color: tokens.colour['ink-soft'] },
  error: { marginTop: tokens.space.sm, fontSize: tokens.font.size.sm, color: tokens.colour.terracotta },
});
