// Route `collection-new` (WR-153): name a new, empty collection. Draft — вид проверяет Aika: there is no mockup; built
// only from DESIGN.md components with its tokens. The client only trims the name (`newCollection.ts`); the server
// decides whether it is valid or taken, and its refusal is shown under the field.
import { useEffect, useRef, useState } from 'react';
import { ScrollView, StyleSheet, Text, View } from 'react-native';
import { createCollection } from '../api/collections.ts';
import { failureText } from '../builder.ts';
import { API_URL } from '../config.ts';
import type { ScreenProps } from '../nav.ts';
import { leaveAfterCreate, nameError, trimmedName, whileAlive } from '../newCollection.ts';
import { Button } from '../ui/Button.tsx';
import { ScreenTitle } from '../ui/ScreenTitle.tsx';
import { TextField } from '../ui/TextField.tsx';
import { tokens } from '../ui/tokens.ts';

export function NewCollection({ back, reset }: ScreenProps) {
  const [text, setText] = useState('');
  const [fieldError, setFieldError] = useState<string | null>(null);
  const [topError, setTopError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  // False once the screen is gone: a reply that lands later is dropped (`whileAlive`), see DECISIONS.md WR-153.
  const alive = useRef(true);
  useEffect(() => {
    alive.current = true;
    return () => {
      alive.current = false;
    };
  }, []);

  const change = (next: string) => {
    setText(next);
    setFieldError(null);
    setTopError(null);
  };

  const create = () => {
    if (saving) return;
    setSaving(true);
    setFieldError(null);
    setTopError(null);
    const isAlive = () => alive.current;
    createCollection(API_URL, trimmedName(text))
      .then(whileAlive(isAlive, () => leaveAfterCreate({ reset })))
      .catch(
        whileAlive(isAlive, (e: unknown) => {
          const forField = nameError(e);
          if (forField !== null) setFieldError(forField);
          else setTopError(failureText(e));
          setSaving(false);
        }),
      );
  };

  return (
    <ScrollView style={styles.root} contentContainerStyle={styles.content} testID="screen">
      <View style={styles.header}>
        <Button label="‹ Назад" kind="quiet" onPress={back} />
        <View style={styles.title}>
          <ScreenTitle title="Новая подборка" />
        </View>
      </View>
      {topError !== null && <Text style={styles.error}>{topError}</Text>}
      <View style={styles.field}>
        <TextField
          label="Название"
          value={text}
          onChange={change}
          placeholder="Например, Офис"
          error={fieldError}
          editable={!saving}
        />
      </View>
      <View style={styles.action}>
        <Button label="Создать" onPress={create} />
      </View>
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  root: { flex: 1 },
  content: { paddingBottom: tokens.space.lg },
  header: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', gap: tokens.space.sm },
  title: { flex: 1 },
  field: { marginTop: tokens.space.md },
  action: { marginTop: tokens.space.md },
  error: { marginTop: tokens.space.sm, fontSize: tokens.font.size.sm, color: tokens.colour.terracotta },
});
