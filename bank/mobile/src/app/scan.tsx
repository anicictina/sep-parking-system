import { CameraView, useCameraPermissions, type BarcodeScanningResult } from 'expo-camera';
import { Redirect, useFocusEffect, useRouter } from 'expo-router';
import { useCallback, useRef, useState } from 'react';
import { ScrollView, StyleSheet, Text, TextInput, View } from 'react-native';
import { useSession } from '@/lib/session';
import { Button, Card, colors } from '@/lib/ui';

/** "IPS skeniraj": reads the NBS IPS QR code with the camera (or a pasted payload as a fallback). */
export default function ScanScreen() {
  const router = useRouter();
  const { user } = useSession();
  const [permission, requestPermission] = useCameraPermissions();
  const [focused, setFocused] = useState(true);
  const [manual, setManual] = useState('');
  const handled = useRef(false);

  // Only one camera preview may be active; also re-arm the scanner when the user comes back.
  useFocusEffect(
    useCallback(() => {
      handled.current = false;
      setFocused(true);
      return () => setFocused(false);
    }, []),
  );

  const proceed = useCallback(
    (payload: string) => {
      if (handled.current || !payload.trim()) return;
      handled.current = true;
      router.push({ pathname: '/confirm', params: { payload: payload.trim() } });
    },
    [router],
  );

  const onScanned = useCallback((result: BarcodeScanningResult) => proceed(result.data), [proceed]);

  if (!user) {
    return <Redirect href="/" />;
  }

  return (
    <ScrollView contentContainerStyle={styles.container} keyboardShouldPersistTaps="handled">
      {!permission ? null : permission.granted ? (
        <View style={styles.cameraFrame}>
          {focused && (
            <CameraView
              style={StyleSheet.absoluteFill}
              facing="back"
              barcodeScannerSettings={{ barcodeTypes: ['qr'] }}
              onBarcodeScanned={onScanned}
            />
          )}
          <View style={styles.target} pointerEvents="none" />
        </View>
      ) : (
        <Card>
          <Text style={styles.text}>Za skeniranje QR koda potrebna je dozvola za kameru.</Text>
          {permission.canAskAgain ? (
            <Button title="Dozvoli kameru" onPress={requestPermission} />
          ) : (
            <Text style={styles.muted}>Dozvolu uključite u podešavanjima telefona.</Text>
          )}
        </Card>
      )}

      <Text style={styles.muted}>Usmerite kameru ka QR kodu na stranici za plaćanje.</Text>

      <Card style={styles.manual}>
        <Text style={styles.text}>Ili nalepite sadržaj QR koda</Text>
        <TextInput
          style={styles.input}
          value={manual}
          onChangeText={setManual}
          placeholder="K:PR|V:01|C:1|R:...|N:...|I:RSD...|SF:..."
          autoCapitalize="none"
          autoCorrect={false}
          multiline
        />
        <Button
          title="Nastavi"
          variant="secondary"
          disabled={!manual.trim()}
          onPress={() => {
            handled.current = false;
            proceed(manual);
          }}
        />
      </Card>
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  container: { padding: 20, paddingBottom: 40 },
  cameraFrame: {
    aspectRatio: 1,
    borderRadius: 16,
    overflow: 'hidden',
    backgroundColor: '#000',
    alignItems: 'center',
    justifyContent: 'center',
  },
  target: { width: '65%', aspectRatio: 1, borderWidth: 3, borderColor: '#FFFFFF', borderRadius: 16, opacity: 0.85 },
  text: { fontSize: 15, color: colors.text },
  muted: { fontSize: 13, color: colors.muted, marginTop: 12, textAlign: 'center' },
  manual: { marginTop: 20 },
  input: {
    borderWidth: 1,
    borderColor: colors.border,
    borderRadius: 8,
    padding: 10,
    marginTop: 8,
    minHeight: 70,
    fontSize: 13,
    color: colors.text,
    textAlignVertical: 'top',
  },
});
