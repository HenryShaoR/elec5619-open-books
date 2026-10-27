# Online Bookstore & Review Hub
## Summary of the problem the project is addressing: 
This is a full-stack **Online Bookstore & Review Hub** consists of an Admin management system and User purchasing website, that helps everyone to build and open a bookstore online.
Nowadays, many people have books sitting unused in their rooms and some of them could be fresh that can be traded to other people to make profit from it. There are still many bookstore owners who want an official way to register their book on external websites so that they can extend their target customer to all around the country. Our system aims to make a book trading system that allows everyone (including bookstore owner) to attend and trade via our website.

## High-level goals:
The overall goal of this project is to build an online web platform for selling and buying digital and physical books, targeting everyone including the bookstore owner

- User can view both digital and physical books
- User can list all books by author/genre
- User can rate and review a book
- User can purchase a book

## Main features of the project:
- Log in/out, register, forget password(password should be reset using registered email)
- User can view their own profile and make modification to it
- User can view the available books in the store, which can be sorted based on author, book title, genre, rating and recommendations
- User can search for a book by a specific ISBN, name of the author, name of the book
- User can use AI chatbot to find a book based on prompt
- User can comment and give a rating to a book that they have purchased/borrowed
- User can view the rating of a book and its comments from other readers
- User can sell a book by setting a price and uploading the book, the ISBN will be automatically allocated
- [OPTIONAL] User can borrow a book
- [OPTIONAL] Publisher can create an account with the books they are selling, user can also search for a named publisher and the books they are published.
- [OPTIONAL] Loyalty discount for certain books after meeting certain conditions, to be further decided
- User can add book to a shopping cart, which they view, delete, add item and change how they would like to get a book (buy/borrow)
- User can see the history of his purchase
- User can purchase a book using Stripe, PayPal, [OPTIONAL ApplePay]
- Administrator can suspend a user, add/remove a book for sell/borrow
- User can raise a ticket to administrator, and administrator can respond and react to a ticket

## Team Roles and Responsibility:

Name | Role | Responsibility
---------- | ------- | ---------------
Henry Shao | Developer, Tester | Responsible for leading the development and testing
Jason Liu | Product Owner, Developer |  Responsible for maintaining product backlog in Jira
Tristan Chen | Scrum Master, Tester | Responsible for exercising Scrum events
Yunhai Wang  | Developer, Tester |  Responsible for development and testing
Junyao Wang | Developer, Tester | Responsible for development and testing


Stripe checkout setup, API behavior, and recovery instructions are in [doc/stripe.md](doc/stripe.md).

User requests, return/refund rules, sell approval, and ticket APIs are documented in [doc/tickets.md](doc/tickets.md).
