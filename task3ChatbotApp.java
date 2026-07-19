import javax.swing.*;
import javax.swing.text.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.nio.file.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.List;
import java.util.regex.*;
public class ChatbotApp {

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            ChatEngine engine = new ChatEngine();
            new ChatWindow(engine).setVisible(true);
        });
    }

    static class NLP {

        private static final Set<String> STOP_WORDS = new HashSet<>(Arrays.asList(
                "a", "an", "the", "is", "are", "am", "was", "were", "be", "been",
                "i", "you", "he", "she", "it", "we", "they", "my", "your", "me",
                "to", "of", "in", "on", "at", "for", "with", "and", "or", "but",
                "do", "does", "did", "can", "could", "would", "should", "will",
                "please", "so", "just", "there", "this", "that", "as", "if"
        ));
        static List<String> tokenize(String text) {
            String cleaned = text.toLowerCase().replaceAll("[^a-z0-9\\s]", " ");
            String[] parts = cleaned.trim().split("\\s+");
            List<String> tokens = new ArrayList<>();
            for (String p : parts) {
                if (!p.isEmpty() && !STOP_WORDS.contains(p)) tokens.add(p);
            }
            return tokens;
        }
        static String stem(String word) {
            if (word.length() > 4 && word.endsWith("ing")) return word.substring(0, word.length() - 3);
            if (word.length() > 3 && word.endsWith("ed")) return word.substring(0, word.length() - 2);
            if (word.length() > 3 && word.endsWith("es")) return word.substring(0, word.length() - 2);
            if (word.length() > 3 && word.endsWith("s")) return word.substring(0, word.length() - 1);
            return word;
        }

        static Set<String> stemmedSet(List<String> tokens) {
            Set<String> set = new HashSet<>();
            for (String t : tokens) set.add(stem(t));
            return set;
        }
        static double jaccard(Set<String> a, Set<String> b) {
            if (a.isEmpty() || b.isEmpty()) return 0.0;
            Set<String> intersection = new HashSet<>(a);
            intersection.retainAll(b);
            Set<String> union = new HashSet<>(a);
            union.addAll(b);
            return (double) intersection.size() / (double) union.size();
        }
    }
    static class Intent {
        String tag;
        List<String> patterns = new ArrayList<>();     
        List<String> responses = new ArrayList<>();    
        List<Set<String>> patternTokens = new ArrayList<>(); 

        Intent(String tag) { this.tag = tag; }

        void addPattern(String p) {
            patterns.add(p);
            patternTokens.add(NLP.stemmedSet(NLP.tokenize(p)));
        }

        void addResponse(String r) { responses.add(r); }

        String randomResponse() {
            return responses.get(new Random().nextInt(responses.size()));
        }
    }
    static class ChatEngine {

        private final List<Intent> intents = new ArrayList<>();
        private final double CONFIDENCE_THRESHOLD = 0.30;
        private final File knowledgeFile = new File("chatbot_knowledge.txt");
        private String userName = null;

        ChatEngine() {
            loadBuiltInFAQs();
            loadPersistedKnowledge();
        }
        private void loadBuiltInFAQs() {

            addIntent("greeting",
                    new String[]{"hi", "hello", "hey", "good morning", "good evening", "hey there", "yo"},
                    new String[]{"Hello! How can I help you today?", "Hi there! What can I do for you?", "Hey! Ask me anything."});

            addIntent("farewell",
                    new String[]{"bye", "goodbye", "see you", "exit", "quit", "talk later"},
                    new String[]{"Goodbye! Have a great day.", "See you later!", "Bye! Come back anytime."});

            addIntent("thanks",
                    new String[]{"thanks", "thank you", "appreciate it", "thanks a lot"},
                    new String[]{"You're welcome!", "Anytime!", "Happy to help!"});

            addIntent("bot_identity",
                    new String[]{"what is your name", "who are you", "what are you"},
                    new String[]{"I'm a Java-based AI chatbot built with rule-based and NLP-style logic.", "I'm your virtual assistant, running entirely in Java."});

            addIntent("bot_creator",
                    new String[]{"who made you", "who created you", "who built you"},
                    new String[]{"I was built as a Java Swing application demonstrating NLP and chatbot techniques."});

            addIntent("how_are_you",
                    new String[]{"how are you", "how are you doing", "how is it going"},
                    new String[]{"I'm just a program, but I'm running smoothly! How about you?"});

            addIntent("capabilities",
                    new String[]{"what can you do", "help me", "what do you do", "how can you help"},
                    new String[]{"I can answer frequently asked questions, chat casually, do simple math, tell you the date/time, and I can even learn new answers if you teach me using: teach: question => answer"});

            addIntent("time",
                    new String[]{"what time is it", "current time", "tell me the time"},
                    new String[]{"__TIME__"});

            addIntent("date",
                    new String[]{"what is the date", "today's date", "what day is it"},
                    new String[]{"__DATE__"});

            addIntent("joke",
                    new String[]{"tell me a joke", "make me laugh", "say something funny"},
                    new String[]{"Why do programmers prefer dark mode? Because light attracts bugs!",
                                 "Why did the Java developer wear glasses? Because they couldn't C#!",
                                 "I would tell you a UDP joke, but you might not get it."});

            addIntent("faq_java",
                    new String[]{"what is java", "explain java programming language"},
                    new String[]{"Java is a class-based, object-oriented programming language designed to be platform-independent via the JVM."});

            addIntent("faq_ai",
                    new String[]{"what is artificial intelligence", "define ai", "what is ai"},
                    new String[]{"Artificial Intelligence is the field of computer science focused on building systems that can perform tasks requiring human-like intelligence."});

            addIntent("faq_nlp",
                    new String[]{"what is nlp", "what is natural language processing"},
                    new String[]{"NLP, or Natural Language Processing, is a branch of AI that helps computers understand, interpret, and generate human language."});

            addIntent("faq_ml",
                    new String[]{"what is machine learning", "define machine learning"},
                    new String[]{"Machine Learning is a subset of AI where systems learn patterns from data instead of being explicitly programmed for every rule."});

            addIntent("faq_chatbot",
                    new String[]{"what is a chatbot", "define chatbot"},
                    new String[]{"A chatbot is a software application that simulates human conversation using rules, NLP, and/or machine learning."});

            addIntent("faq_gui",
                    new String[]{"what gui does this use", "what interface is this", "how does the gui work"},
                    new String[]{"This chatbot uses Java Swing to render a real-time chat window with a message list and input box."});

            addIntent("faq_hours",
                    new String[]{"what are your working hours", "when are you available", "are you available 24 7"},
                    new String[]{"I'm available 24/7 since I run locally on your machine!"});

            addIntent("faq_contact",
                    new String[]{"how do i contact support", "how can i reach support", "contact information"},
                    new String[]{"For this demo project, you can extend the knowledge base to include your own support contact details."});

            addIntent("name_intro",
                    new String[]{"my name is", "i am called", "call me"},
                    new String[]{"__SET_NAME__"});

            addIntent("small_talk_weather",
                    new String[]{"what is the weather", "is it raining", "how is the weather today"},
                    new String[]{"I don't have live weather access in this offline demo, but you could integrate a weather API here!"});

            addIntent("compliment",
                    new String[]{"you are smart", "good job", "you are helpful", "nice bot"},
                    new String[]{"Thank you, that's kind of you to say!", "I appreciate that!"});
        }

        private void addIntent(String tag, String[] patterns, String[] responses) {
            Intent intent = new Intent(tag);
            for (String p : patterns) intent.addPattern(p);
            for (String r : responses) intent.addResponse(r);
            intents.add(intent);
        }
        private void loadPersistedKnowledge() {
            if (!knowledgeFile.exists()) return;
            try {
                List<String> lines = Files.readAllLines(knowledgeFile.toPath());
                for (String line : lines) {
                    String[] parts = line.split("=>", 2);
                    if (parts.length == 2) {
                        String q = parts[0].trim();
                        String a = parts[1].trim();
                        addIntent("learned_" + q.hashCode(), new String[]{q}, new String[]{a});
                    }
                }
            } catch (IOException e) {
                System.err.println("Could not load learned knowledge: " + e.getMessage());
            }
        }

        private void persistKnowledge(String question, String answer) {
            try (BufferedWriter bw = new BufferedWriter(new FileWriter(knowledgeFile, true))) {
                bw.write(question + " => " + answer);
                bw.newLine();
            } catch (IOException e) {
                System.err.println("Could not persist knowledge: " + e.getMessage());
            }
        }

        String getResponse(String userInput) {
            String trimmed = userInput.trim();
            if (trimmed.isEmpty()) return "Please type something so I can help.";
            if (trimmed.toLowerCase().startsWith("teach:")) {
                return handleTeaching(trimmed.substring(6).trim());
            }
            String mathResult = tryMath(trimmed);
            if (mathResult != null) return mathResult;
            List<String> tokens = NLP.tokenize(trimmed);
            Set<String> inputStems = NLP.stemmedSet(tokens);

            Intent best = null;
            double bestScore = 0.0;

            for (Intent intent : intents) {
                for (Set<String> patternSet : intent.patternTokens) {
                    double score = NLP.jaccard(inputStems, patternSet);
                    if (trimmed.toLowerCase().contains(String.join(" ", patternSet))) {
                        score += 0.2;
                    }
                    if (score > bestScore) {
                        bestScore = score;
                        best = intent;
                    }
                }
            }

            if (best != null && bestScore >= CONFIDENCE_THRESHOLD) {
                return resolveSpecial(best.tag, best.randomResponse(), trimmed);
            }
            return "I'm not sure I understand yet. You can teach me with:\n" +
                   "  teach: your question => the answer\n" +
                   "and I'll remember it next time!";
        }

        private String resolveSpecial(String tag, String response, String rawInput) {
            switch (response) {
                case "__TIME__":
                    return "The current time is " + new SimpleDateFormat("hh:mm:ss a").format(new Date()) + ".";
                case "__DATE__":
                    return "Today's date is " + new SimpleDateFormat("EEEE, MMMM d, yyyy").format(new Date()) + ".";
                case "__SET_NAME__":
                    Matcher m = Pattern.compile("(?:my name is|i am called|call me)\\s+([a-zA-Z]+)",
                            Pattern.CASE_INSENSITIVE).matcher(rawInput);
                    if (m.find()) {
                        userName = m.group(1);
                        return "Nice to meet you, " + userName + "!";
                    }
                    return "Nice to meet you!";
                default:
                    if (userName != null && response.contains("How can I help")) {
                        return "Hello again, " + userName + "! How can I help you today?";
                    }
                    return response;
            }
        }

        private String handleTeaching(String body) {
            String[] parts = body.split("=>", 2);
            if (parts.length != 2 || parts[0].trim().isEmpty() || parts[1].trim().isEmpty()) {
                return "To teach me, use the format:\n  teach: question => answer";
            }
            String question = parts[0].trim();
            String answer = parts[1].trim();
            addIntent("learned_" + question.hashCode(), new String[]{question}, new String[]{answer});
            persistKnowledge(question, answer);
            return "Got it! I've learned: \"" + question + "\" -> \"" + answer + "\"";
        }

        private String tryMath(String input) {
            Matcher m = Pattern.compile("^(-?\\d+(?:\\.\\d+)?)\\s*([+\\-*/])\\s*(-?\\d+(?:\\.\\d+)?)$").matcher(input.trim());
            if (!m.matches()) return null;
            double a = Double.parseDouble(m.group(1));
            String op = m.group(2);
            double b = Double.parseDouble(m.group(3));
            double result;
            switch (op) {
                case "+": result = a + b; break;
                case "-": result = a - b; break;
                case "*": result = a * b; break;
                case "/":
                    if (b == 0) return "I can't divide by zero!";
                    result = a / b; break;
                default: return null;
            }
            if (result == Math.floor(result)) {
                return "That equals " + (long) result + ".";
            }
            return "That equals " + result + ".";
        }
    }
    static class ChatWindow extends JFrame {

        private final ChatEngine engine;
        private final JTextPane chatPane = new JTextPane();
        private final JTextField inputField = new JTextField();
        private final SimpleDateFormat timeFmt = new SimpleDateFormat("hh:mm a");

        ChatWindow(ChatEngine engine) {
            super("Java AI Chatbot");
            this.engine = engine;
            buildUI();
        }

        private void buildUI() {
            setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            setSize(560, 680);
            setLocationRelativeTo(null);
            setLayout(new BorderLayout());

            JLabel header = new JLabel("  🤖 AI Chatbot Assistant", SwingConstants.LEFT);
            header.setOpaque(true);
            header.setBackground(new Color(51, 102, 204));
            header.setForeground(Color.WHITE);
            header.setFont(new Font("SansSerif", Font.BOLD, 18));
            header.setPreferredSize(new Dimension(560, 48));
            add(header, BorderLayout.NORTH);
            chatPane.setEditable(false);
            chatPane.setFont(new Font("SansSerif", Font.PLAIN, 14));
            chatPane.setMargin(new Insets(10, 10, 10, 10));
            JScrollPane scrollPane = new JScrollPane(chatPane);
            scrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_ALWAYS);
            add(scrollPane, BorderLayout.CENTER);

            JPanel inputPanel = new JPanel(new BorderLayout(8, 8));
            inputPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
            inputField.setFont(new Font("SansSerif", Font.PLAIN, 14));
            JButton sendButton = new JButton("Send");
            sendButton.setBackground(new Color(51, 102, 204));
            sendButton.setForeground(Color.WHITE);
            sendButton.setFocusPainted(false);

            inputPanel.add(inputField, BorderLayout.CENTER);
            inputPanel.add(sendButton, BorderLayout.EAST);
            add(inputPanel, BorderLayout.SOUTH);

            ActionListener sendAction = e -> handleSend();
            sendButton.addActionListener(sendAction);
            inputField.addActionListener(sendAction);

            appendMessage("Bot", "Hello! I'm your AI chatbot. Ask me a question, say hi, " +
                    "or teach me new answers with:\n  teach: question => answer", false);

            inputField.requestFocusInWindow();
        }

        private void handleSend() {
            String text = inputField.getText().trim();
            if (text.isEmpty()) return;
            appendMessage("You", text, true);
            inputField.setText("");
           javax.swing.Timer timer = new javax.swing.Timer(300, e -> {
                String reply = engine.getResponse(text);
                appendMessage("Bot", reply, false);
            });
            timer.setRepeats(false);
            timer.start();
        }

        private void appendMessage(String sender, String message, boolean isUser) {
            StyledDocument doc = chatPane.getStyledDocument();
            Style style = chatPane.addStyle("style", null);
            StyleConstants.setForeground(style, isUser ? new Color(20, 20, 20) : new Color(0, 80, 160));
            StyleConstants.setBold(style, true);

            try {
                String time = timeFmt.format(new Date());
                doc.insertString(doc.getLength(), sender + "  ", style);
                Style timeStyle = chatPane.addStyle("time", null);
                StyleConstants.setForeground(timeStyle, Color.GRAY);
                StyleConstants.setItalic(timeStyle, true);
                doc.insertString(doc.getLength(), "(" + time + ")\n", timeStyle);

                Style bodyStyle = chatPane.addStyle("body", null);
                StyleConstants.setForeground(bodyStyle, Color.BLACK);
                doc.insertString(doc.getLength(), message + "\n\n", bodyStyle);
            } catch (BadLocationException ex) {
                ex.printStackTrace();
            }
            chatPane.setCaretPosition(doc.getLength());
        }
    }
}
