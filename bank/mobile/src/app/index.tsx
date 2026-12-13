import { Redirect } from 'expo-router';
import { useState } from 'react';
import {
  ActivityIndicator,
  KeyboardAvoidingView,
  Platform,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';
import { ApiError } from '@/lib/api';
import { useSession } from '@/lib/session';
import { Button, Card, ErrorText, colors } from '@/lib/ui';

/** Sign-in: several bank customers can use the app, each paying from their own account. */
export default function LoginScreen() {
  const { ready, user, baseUrl } = useSession();

  if (!ready) {
    return <ActivityIndicator style={styles.loader} color={colors.primary} />;
  }
  if (user) {
    return <Redirect href="/home" />;
  }
  // Rendered only once the stored bank address is loaded, so the form can start with it.
  return <LoginForm initialUrl={baseUrl} />;
}

function LoginForm({ initialUrl }: { initialUrl: string }) {
  const { login, detectedUrl } = useSession();
  const [url, setUrl] = useState(initialUrl);
  // The address field is shown only when the address was not found automatically or the user asks for it.
  const [editingUrl, setEditingUrl] = useState(!initialUrl || initialUrl !== detectedUrl);
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function submit() {
    setError(null);
    if (!url.trim() || !username.trim() || !password) {
      setError('Unesite adresu banke, korisničko ime i lozinku.');
      return;
    }
    setLoading(true);
    try {
      await login(url, username, password);
    } catch (caught) {
      setError(caught instanceof ApiError ? caught.message : 'Prijava nije uspela.');
      if (!(caught instanceof ApiError) || caught.status === 0) {
        setEditingUrl(true); // the bank could not be reached: let the user check the address
      }
    } finally {
      setLoading(false);
    }
  }

  return (
    <KeyboardAvoidingView style={styles.flex} behavior={Platform.OS === 'ios' ? 'padding' : undefined}>
      <ScrollView contentContainerStyle={styles.container} keyboardShouldPersistTaps="handled">
        <Text style={styles.title}>Mobilno bankarstvo</Text>
        <Text style={styles.subtitle}>Prijavite se da biste plaćali skeniranjem IPS QR koda.</Text>

        <Card>
          <Text style={styles.label}>Korisničko ime</Text>
          <TextInput
            style={styles.input}
            value={username}
            onChangeText={setUsername}
            placeholder="ana"
            autoCapitalize="none"
            autoCorrect={false}
            textContentType="username"
          />

          <Text style={styles.label}>Lozinka</Text>
          <TextInput
            style={styles.input}
            value={password}
            onChangeText={setPassword}
            secureTextEntry
            textContentType="password"
            onSubmitEditing={submit}
          />

          {editingUrl ? (
            <>
              <Text style={styles.label}>Adresa banke</Text>
              <TextInput
                style={styles.input}
                value={url}
                onChangeText={setUrl}
                placeholder="http://192.168.1.5:8090"
                autoCapitalize="none"
                autoCorrect={false}
                keyboardType="url"
              />
              <Text style={styles.hint}>
                IP adresa računara na kom radi banka i port 8090, u istoj Wi-Fi mreži kao telefon.
              </Text>
            </>
          ) : null}

          <ErrorText>{error}</ErrorText>
          <Button title="Prijava" onPress={submit} loading={loading} />

          {editingUrl ? null : (
            <Pressable onPress={() => setEditingUrl(true)} hitSlop={8} style={styles.addressRow}>
              <Text style={styles.hint}>
                Banka: {url} · <Text style={styles.link}>Promeni</Text>
              </Text>
            </Pressable>
          )}
        </Card>

        <View style={styles.demo}>
          <Text style={styles.hint}>Demo korisnici: ana / Ana-Kupac-2026, marko / Marko-Kupac-2026,</Text>
          <Text style={styles.hint}>petar / Petar-Kupac-2026 (nedovoljno sredstava)</Text>
        </View>
      </ScrollView>
    </KeyboardAvoidingView>
  );
}

const styles = StyleSheet.create({
  flex: { flex: 1 },
  loader: { marginTop: 48 },
  container: { padding: 20, paddingBottom: 40 },
  title: { fontSize: 26, fontWeight: '700', color: colors.text, marginTop: 8 },
  subtitle: { fontSize: 15, color: colors.muted, marginTop: 4, marginBottom: 20 },
  label: { fontSize: 13, color: colors.muted, marginTop: 12, marginBottom: 4 },
  input: {
    borderWidth: 1,
    borderColor: colors.border,
    borderRadius: 8,
    paddingHorizontal: 12,
    paddingVertical: 10,
    fontSize: 16,
    color: colors.text,
    backgroundColor: '#FFFFFF',
  },
  hint: { fontSize: 12, color: colors.muted, marginTop: 4 },
  addressRow: { marginTop: 12, alignItems: 'center' },
  link: { color: colors.primary, fontWeight: '600' },
  demo: { marginTop: 16, alignItems: 'center' },
});
